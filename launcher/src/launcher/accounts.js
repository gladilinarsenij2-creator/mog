'use strict';
const {Auth,Xbox}=require('msmc');
const {randomUUID}=require('node:crypto');
const path=require('node:path');
const {matches}=require('./transfers');
const form={'Content-Type':'application/x-www-form-urlencoded'};
const json={'Content-Type':'application/json'};
const ms='https://login.microsoftonline.com/consumers/oauth2/v2.0/';
const scope='XboxLive.signin offline_access';
const wait=ms=>new Promise(r=>setTimeout(r,ms));
async function post(url,body,headers=json,oauth=false) {
  const r=await fetch(url,{method:'POST',headers,redirect:'error',signal:AbortSignal.timeout(22000),
    body:headers===json?JSON.stringify(body):new URLSearchParams(body)});
  if(!r.ok && !(oauth&&r.status===400))throw Error('Авторизация '+new URL(url).hostname+' · HTTP '+r.status);
  return r.json();
}
function client(){
  const id=process.env.HIT_MICROSOFT_CLIENT_ID;
  if(!id)throw Error('Для входа по коду нужен HIT_MICROSOFT_CLIENT_ID');
  return id;
}
async function deviceToken(dialog,shell){
  const client_id=client();
  const ticket=await post(ms+'devicecode',{client_id,scope},form);
  if(!ticket.user_code||!ticket.device_code)throw Error('Не получен код Microsoft');
  const end=Date.now()+ticket.expires_in*1000;
  let delay=Math.max(5,ticket.interval||5);
  const url=new URL(ticket.verification_uri);
  if(url.protocol!=='https:'||!['www.microsoft.com','microsoft.com','login.microsoftonline.com','microsoft.com','login.live.com'].includes(url.hostname))
    throw Error('Неверный адрес входа Microsoft');
  const answer=await dialog.showMessageBox({type:'info',buttons:['Открыть Microsoft','Отмена'],cancelId:1,
    message:'Код входа Microsoft — '+ticket.user_code,detail:'Введи его на странице Microsoft. Сохрани код до перехода. Никому его не пересылай.'});
  if(answer.response!==0)throw Error('Вход отменён');
  await shell.openExternal(url.href);
  while(Date.now()<end){
    await wait(delay*1000);
    const auth=await post(ms+'token',{grant_type:'urn:ietf:params:oauth:grant-type:device_code',client_id,device_code:ticket.device_code},form,true);
    if(auth.access_token&&auth.refresh_token)return auth;
    if(auth.error==='slow_down')delay+=5;
    else if(auth.error!=='authorization_pending')throw Error('Вход Microsoft отменён или срок кода истёк');
  }
  throw Error('Срок кода истёк');
}
async function minecraft(tokens){
  const result=await post('https://user.auth.xboxlive.com/user/authenticate',{
    Properties:{AuthMethod:'RPS',SiteName:'user.auth.xboxlive.com',RpsTicket:'d='+tokens.access_token},
    RelyingParty:'http://auth.xboxlive.com',TokenType:'JWT'
  });
  const mc=await new Xbox(new Auth('select_account'),tokens,result).getMinecraft();
  if(mc.isDemo())throw Error('Для сетевого входа нужен профиль Minecraft Java');
  return mc;
}
function provider(id){
  if(id==='ely')return {base:'https://authserver.ely.by/auth/',agent:'ely.by'};
  if(id!=='ygg'||!process.env.HIT_YGG_ROOT)throw Error('Укажи доверенный HIT_YGG_ROOT');
  const root=new URL(process.env.HIT_YGG_ROOT);
  if(root.protocol!=='https:'||root.username||root.password||root.hash||root.search)throw Error('Требуется HTTPS без параметров');
  root.pathname=root.pathname.replace(/\/?$/,'/');
  return {base:root.href+'authserver/',agent:root.href};
}
async function agent(id){
  const file=process.env.HIT_AUTHLIB_JAR, hash=process.env.HIT_AUTHLIB_SHA256;
  if(!file || !path.isAbsolute(file)|| !/^[a-f0-9]{64}$/i.test(hash||'') || !await matches(file,hash))
    throw Error('Нужны доверенный HIT_AUTHLIB_JAR и его HIT_AUTHLIB_SHA256');
  return '-javaagent:'+file+'='+provider(id).agent;
}
function accounts({safeStorage,ipcMain,dialog,shell,db,save}){
  const seal=value=>{
    if(!safeStorage.isEncryptionAvailable() || (process.platform==='linux'&&safeStorage.getSelectedStorageBackend()==='basic_text'))
      throw Error('Недоступно системное хранилище ключей');
    return safeStorage.encryptString(value).toString('base64');
  };
  const unseal=value=>safeStorage.decryptString(Buffer.from(value,'base64'));
  let session;
  const store=(profile,t,flow)=>{
    const publicData={type:'microsoft',name:profile.name,uuid:profile.id};
    db.account={...publicData,sealed:seal(t),flow};save(db);
    return publicData;
  };
  ipcMain.handle('hit:provider',()=>({ygg:process.env.HIT_YGG_ROOT?provider('ygg').base:null}));
  ipcMain.handle('hit:login',async(e,id,credentials)=>{
    if(id==='device'){
      const tokens=await deviceToken(dialog,shell);
      return store((await minecraft(tokens)).profile,tokens.refresh_token,id);
    }
    await agent(id);
    const {base}=provider(id);
    const clientToken=randomUUID();
    const res=await post(base+'authenticate',{agent:{name:'Minecraft',version:1},clientToken,username:credentials.username,password:credentials.password});
    if(!res.accessToken||!res.selectedProfile?.id||!res.selectedProfile.name)throw Error('Нет выбранного профиля');
    const profile={type:id,name:res.selectedProfile.name,uuid:res.selectedProfile.id};
    session={account:profile,auth:{name:profile.name,uuid:profile.uuid,access_token:res.accessToken,
      client_token:res.clientToken||clientToken,meta:{type:'mojang'},user_properties:{}}};
    db.account=profile;save(db);return {...profile};
  });
  return {store,forget:()=>{session=undefined;},async authorize(acc){
    if(acc.type==='ely'||acc.type==='ygg'){
      if(session?.account!==acc)throw Error('Повтори вход через Hit Studio');
      return session.auth;
    }
    const token=acc.sealed?unseal(acc.sealed):acc.msSave;
    if(acc.flow==='device'){
      const tokens=await post(ms+'token',{client_id:client(),grant_type:'refresh_token',scope,refresh_token:token},form);
      const mc=await minecraft(tokens);
      if(db.account!==acc||mc.profile.id!==acc.uuid)throw Error('Профиль изменился');
      store(mc.profile,tokens.refresh_token||token,'device');return mc.mclc();
    }
    const xbox=await new Auth('select_account').refresh(token);
    const mc=await xbox.getMinecraft();
    if(db.account!==acc||mc.profile.id!==acc.uuid)throw Error('Профиль изменился');
    store(mc.profile,xbox.save(),'browser');return mc.mclc();
  }};
}
function cleanLog(s){
  return String(s).replace(/(--(?:accessToken|clientId|xuid|userProperties)\s+)(?:"[^"]*"|\S+)/gi,'$1[скрыто]')
    .replace(/(Bearer\s+|(?:access_token|refresh_token|client_token|password)["']?\s*[:=]\s*["']?)[^\s"',}]+/gi,'$1[скрыто]');
}
module.exports={accounts,provider,agent,cleanLog};
