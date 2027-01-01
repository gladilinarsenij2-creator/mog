'use strict';
// Trusted groups only. A matching nickname is not proof of account ownership.
// No raw names, server addresses, chat, skin, voice or coordinates on the wire.
const {createHash,randomBytes}=require('node:crypto');
const dgram=require('node:dgram');
const Git=require('./friends-github');
const NAME=/^[a-zA-Z0-9_]{3,16}$/, ID=/^[a-f0-9]{16}$/;
const key=s=>String(s||'').toLowerCase();
const hash=text=>createHash('sha256').update('hit-presence-v1:'+text).digest('hex').slice(0,24);
const address=s=>key(s).trim().replace(/:25565$/,'').replace(/\.$/,'');
const tag=(id,a,b)=>hash(id+':'+key(a)+'>'+key(b));
const serverTag=(id,ip)=>ip?hash(id+':server:'+address(ip)):'';
const LAN_TTL=13000,GIT_TTL=105000, GROUP='239.255.42.78',PORT=46972;
function normalize(list){
  if(!Array.isArray(list))throw Error('Неверный список друзей');
  const seen=new Set(),out=[];
  for(const entry of list){
    const n=String(entry?.name||'').trim();
    if(!NAME.test(n)||seen.has(key(n)))continue;
    seen.add(key(n));out.push({name:n});
  }
  return out;
}
function payload(id,seq,me,people,playing,server){
  return {hit:1,id,seq,mode:playing?'playing':'online',place:playing?serverTag(id,server):'',
    contacts:people.filter(f=>key(f.name)!==key(me)).map(f=>tag(id,me,f.name))};
}
function decode(packet,me,people,servers){
  if(!packet||packet.hit!==1||!ID.test(packet.id)||!Number.isSafeInteger(packet.seq)||packet.seq<0||
    !['playing','online','offline'].includes(packet.mode)||!Array.isArray(packet.contacts)||packet.contacts.length>1500)return [];
  const accepted=new Set(packet.contacts);
  // Only an exact match to an address already saved locally can produce a Join button.
  const ip=packet.mode==='playing'&&packet.place?servers.find(s=>s.ip&&serverTag(packet.id,s.ip)===packet.place)?.ip:undefined;
  return people.filter(f=>key(f.name)!==key(me)&&accepted.has(tag(packet.id,f.name,me)))
    .map(f=>({name:f.name,mode:packet.mode,...(ip?{ip}:{})}));
}
function lanTransport(receive,health,{group=GROUP,port=PORT,localAddress}={}){
  const socket=dgram.createSocket({type:'udp4',reuseAddr:true});
  let ready=false,closed=false;
  socket.on('error',()=>{if(!closed)health(false);});
  socket.on('message',buf=>{
    if(closed||buf.length>1400)return;
    try{receive(JSON.parse(buf.toString('utf8')));}catch{}
  });
  socket.bind(port,'0.0.0.0',()=>{
    if(closed)return;
    try{
      if(localAddress)socket.setMulticastInterface(localAddress);
      socket.addMembership(group,localAddress);socket.setMulticastTTL(1);socket.setMulticastLoopback(true);
      ready=true;health(true);
    }catch{health(false);}
  });
  socket.unref();
  return {
    send(packet){
      if(!ready||closed)return;
      for(let i=0;i<packet.contacts.length;i+=34){
        const bytes=Buffer.from(JSON.stringify({...packet,contacts:packet.contacts.slice(i,i+34)}));
        socket.send(bytes,port,group,err=>{if(err&&!closed)health(false);});
      }
    },
    close(){closed=true;try{socket.close();}catch{}}
  };
}
class Friends {
  constructor({emit=()=>{},now=Date.now,transport=lanTransport,store,request,options={},automatic=true}={}){
    this.emit=emit;this.now=now;this.transport=transport;this.store=store;this.request=request;
    this.options=options;this.auto=automatic;this.lan=new Map();this.remote=new Map();
    this.id=randomBytes(8).toString('hex');this.seq=0;this.me='';this.people=[];this.servers=[];
    this.phase='idle';this.time=0;this.lanOn=false;this.error='';this.stopped=false;this.rev=0;
    this.next=0;this.lastWrite=0;this.failure=0;this.blocked=0;
  }
  start(db){
    try{
      const c=this.store?.load();
      if(c)this.cloud={name:c.name,repo:c.repo,api:Git.client(c.repo,c.token,this.request)};
    }catch{this.error='Не удалось открыть ключ. Подключи группу заново.';this.locked=true;}
    this.configure(db);
    if(this.auto){this.timer=setInterval(()=>this.tick(),1000);this.timer.unref?.();}
  }
  configure(db){
    const me=NAME.test(db.account?.name)?db.account.name:'';
    const people=normalize(db.friends),servers=(db.servers||[]).filter(s=>typeof s?.ip==='string').map(({ip})=>({ip}));
    const on=db.friendsLAN!==false;
    const signature=JSON.stringify([me,people,servers,on]);
    if(this.signature===signature)return;
    this.signature=signature;
    if(this.wanted()&&this.transportObj)this.announce(true);
    if(key(this.me)!==key(me)){this.lan.clear();this.remote.clear();}
    this.me=me;this.people=people;this.servers=servers;this.lanOn=on;
    if(!this.lanOn||!this.wanted()){
      this.transportObj?.close();this.transportObj=null;this.lan.clear();this.lanReady=false;
    }else if(!this.transportObj)this.openLAN();
    this.changed();
  }
  openLAN(){
    this.openedAt=this.now();
    try{
      this.transportObj=this.transport(p=>this.receive(p),ok=>{
        this.lanReady=ok;this.lastLAN=0;this.publish();
        if(ok)this.announce();
      },this.options);
    }catch{this.lanReady=false;}
  }
  wanted(){return !!this.me&&this.people.some(p=>key(p.name)!==key(this.me));}
  stage(phase){
    if(phase===this.phase)return;
    this.phase=phase;
    if(phase!=='playing'){this.server='';this.lastWorld=0;}
    this.changed();
  }
  world(g){
    if(this.phase!=='playing')return;
    const ip=g?.inGame&&typeof g.server==='string'&&g.server.length<=260?g.server:'';
    this.lastWorld=this.now();
    if(this.server!==ip){this.server=ip;this.changed();}
  }
  packet(){return payload(this.id,++this.seq,this.me,this.people,this.phase==='playing',this.server);}
  announce(bye=false){
    if(!this.wanted()||!this.transportObj||this.stopped)return;
    const p=this.packet();if(bye)p.mode='offline';
    this.transportObj.send(p);this.lastLAN=this.now();
  }
  receive(p){
    if(!this.lanOn||this.stopped||!p||p.id===this.id||!Array.isArray(p.contacts)||p.contacts.length>34)return;
    const matches=decode(p,this.me,this.people,this.servers);
    if(!matches.length)return;
    const now=this.now();
    for(const entry of matches){
      const k=key(entry.name)+'/'+p.id,old=this.lan.get(k);
      if(old&&old.seq>=p.seq)continue;
      if(this.lan.size>=4000&&!old)continue;
      this.lan.set(k,{...entry,id:p.id,seq:p.seq,expires:now+(p.mode==='offline'?GIT_TTL:LAN_TTL)});
    }
    this.publish();
  }
  changed(){
    this.rev++;this.dirty=true;this.announce();this.publish();
    if(this.auto)this.kick();
  }
  snapshot(){
    const now=this.now(),rows=new Map(),locals=new Set();
    function consider(x){
      if(x.expires<=now||x.mode==='offline')return;
      const n=key(x.name),prev=rows.get(n);
      if(!prev||x.mode==='playing'&&(prev.mode!=='playing'||x.ip))rows.set(n,{mode:x.mode,...(x.ip?{ip:x.ip}:{})});
    }
    for(const v of this.lan.values())if(v.expires>now){locals.add(key(v.name)+'/'+v.id);consider(v);}
    for(const [k,v] of this.remote)if(!locals.has(k))consider(v);
    return {phase:this.phase,me:this.me,lan:this.lanOn,lanReady:!!this.lanReady,repo:this.cloud?.repo||'',
      error:this.error,locked:!!this.locked,connected:!!this.cloud&&!!this.success&&!this.error,
      rows:Object.fromEntries(this.people.filter(p=>rows.has(key(p.name))).map(p=>[key(p.name),rows.get(key(p.name))]))};
  }
  publish(){
    if(this.stopped)return;
    const data=this.snapshot(),s=JSON.stringify(data);
    if(s!==this.previous){this.previous=s;this.emit(data);}
  }
  tick(){
    if(this.stopped)return;
    const now=this.now();
    if(this.server&&now-this.lastWorld>6000)this.world(null);
    if(this.lanOn&&this.wanted()&&!this.lanReady&&now-this.openedAt>30000){this.transportObj?.close();this.openLAN();}
    if(this.lanOn&&this.wanted()&&now-(this.lastLAN||0)>=4000)this.announce();
    for(const map of [this.lan,this.remote])for(const [k,v] of map)if(v.expires<=now)map.delete(k);
    this.publish();if(this.auto)this.kick();
  }
  async connect(repo,token){
    if(this.cloud||this.changing)throw Error('Сначала отключи прежнюю группу.');
    this.changing=true;
    try{
      repo=String(repo).trim();token=String(token).trim();
      const api=Git.client(repo,token,this.request);
      await api.verify();
      const {rows}=await api.list();
      if(rows.length>=Git.MAX)throw Error('В группе уже 100 устройств.');
      const name=Git.device();
      // Verify write access before saving. No account data in this initial record.
      await api.write(name,JSON.stringify({hit:1,mode:'offline',contacts:[]}),false);
      try{this.store.save(repo,token,name);}catch(e){await api.write(name,null).catch(()=>{});throw e;}
      this.cloud={name,repo,api};this.success=true;this.locked=false;this.error='';this.failure=0;
      this.blocked=0;this.next=0;this.lastWrite=this.now();this.hasRow=true;
      this.changed();
      return this.snapshot();
    }finally{this.changing=false;}
  }
  async disconnect(){
    if(this.changing)throw Error('Подожди завершения операции');
    this.changing=true;
    const c=this.cloud;this.cloud=null;this.remote.clear();this.error='';this.locked=false;
    this.success=false;this.hasRow=false;this.publish();
    try{
      this.store.remove();
      await this.job;
      if(c)await c.api.write(c.name,null).catch(()=>{this.error='Ключ удалён. Старая запись истечёт автоматически.';});
      this.publish();return this.snapshot();
    }finally{this.changing=false;}
  }
  kick(){
    if(!this.cloud||this.job||this.stopped||this.changing)return this.job;
    const now=this.now();
    if(now<this.blocked||(now<this.next&&!(this.dirty&&now-this.lastWrite>=3000)))return;
    const c=this.cloud;
    this.job=this.exchange(c).then(()=>{
      if(c!==this.cloud)return;
      this.success=true;this.error='';this.failure=0;this.next=this.now()+15000;
    }).catch(e=>{
      if(c!==this.cloud)return;
      this.error=e.status||/группы|репозиторий|переменных/.test(e.message)?e.message:'Связь с GitHub прервана';
      this.blocked=this.now()+Math.max(e.delay||0,Math.min(300000,15000*2**Math.min(5,this.failure++)));
    }).finally(()=>{this.job=null;this.publish();});
    return this.job;
  }
  async exchange(c){
    if(!this.success||this.now()-(this.verified||0)>300000){await c.api.verify();this.verified=this.now();}
    const {rows,time}=await c.api.list();
    if(c!==this.cloud||this.stopped)return;
    const peers=new Map(),now=this.now();
    this.hasRow=rows.some(v=>v.name===c.name);
    for(const row of rows){
      const age=time-Date.parse(row.updated_at);
      if(row.name===c.name||!Number.isFinite(age)||age< -3000||age>=GIT_TTL||typeof row.value!=='string'||row.value.length>44000)continue;
      try{
        const p=JSON.parse(row.value);
        if(p.id===this.id)continue;
        for(const x of decode(p,this.me,this.people,this.servers))
          peers.set(key(x.name)+'/'+p.id,{...x,expires:now+GIT_TTL-Math.max(0,age)});
      }catch{}
    }
    this.remote=peers;
    if(!this.wanted()){
      if(this.hasRow)await c.api.write(c.name,null);
      this.hasRow=false;this.dirty=false;return;
    }
    if(this.hasRow&&(!this.dirty&&now-this.lastWrite<60000||now-this.lastWrite<3000))return;
    if(!this.hasRow&&rows.length>=Git.MAX)throw Error('Нет свободных переменных группы');
    const rev=this.rev;
    await c.api.write(c.name,JSON.stringify(this.packet()),this.hasRow);
    this.lastWrite=now;this.hasRow=true;this.dirty=this.rev!==rev;
  }
  async stop(){
    if(this.stopped)return;
    this.announce(true);this.stopped=true;clearInterval(this.timer);
    const socket=this.transportObj;
    if(socket)setTimeout(()=>socket.close(),65);
    const c=this.cloud;
    if(c){
      await this.job;
      if(this.hasRow)await c.api.write(c.name,null).catch(()=>{});
    }
  }
}
module.exports={Friends,normalize,lanTransport,payload,decode,LAN_TTL,GIT_TTL};
