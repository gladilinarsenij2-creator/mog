'use strict';
const fs=require('node:fs'),path=require('node:path');
const {spawn}=require('node:child_process');
const {createDownloader,matches}=require('./transfers');
const {rawFetch}=require('./net');
const {manifests}=require('../update.json');
const repo='gladilinarsenij2-creator/mog';
const ver=/^\d{1,5}\.\d{1,5}\.\d{1,5}$/;
function newer(a,b){
  const x=String(a).split('.').map(Number),y=String(b).split('.').map(Number);
  for(let i=0;i<Math.max(x.length,y.length);i++)if((x[i]||0)!==(y[i]||0))return (x[i]||0)>(y[i]||0);
  return false;
}
function allowed(u){
  try{
    const x=new URL(u);
    return x.protocol==='https:'&&!x.port&&!x.username&&!x.password&&!x.hash&&(
      (x.hostname==='raw.githubusercontent.com'&&x.pathname.startsWith('/'+repo+'/'))||
      (x.hostname==='github.com'&&x.pathname.startsWith('/'+repo+'/'))||
      (x.hostname==='cdn.jsdelivr.net'&&x.pathname.startsWith('/gh/'+repo+'@')));
  }catch{return false;}
}
function parse(m,current){
  if(m?.tag_name){
    const a=m.assets?.find(f=>/^Hit-Update-.*\.exe$/i.test(f.name))||m.assets?.find(f=>/Setup.*\.exe$/i.test(f.name));
    m={version:m.tag_name.replace(/^v/,''),url:a?.browser_download_url,size:a?.size,sha256:a?.digest?.replace(/^sha256:/,''),notes:String(m.body||'').split('\n')};
  }
  if(typeof m?.version!=='string'||!ver.test(m.version))throw Error('Некорректная версия обновления');
  if(!newer(m.version,current))return null;
  if(!allowed(m.url)||!Number.isSafeInteger(m.size)||m.size<1||m.size>650*1024*1024||typeof m.sha256!=='string'||!/^[a-f0-9]{64}$/i.test(m.sha256))
    throw Error('Нет проверенной контрольной суммы или адреса обновления');
  return {version:m.version,url:m.url,size:m.size,sha256:m.sha256.toLowerCase(),
    mirrors:Array.isArray(m.mirrors)?m.mirrors.filter(allowed).slice(0,5):[],
    notes:Array.isArray(m.notes)?m.notes.map(t=>String(t).slice(0,190)).slice(0,5):[]};
}
async function requestManifest(url,request){
  const u=new URL(url);u.searchParams.set('t',Date.now().toString());
  const res=await request(u.href,{timeout:8500,headers:{'Cache-Control':'no-cache','Accept':url.includes('/contents/')?'application/vnd.github.raw+json':'application/json'}});
  if(!res.ok){res._abort?.();throw Error('HTTP '+res.status);}
  let timer;
  try{
    if(+res.headers.get('content-length')>262144)throw Error('Неверный размер ответа');
    return await Promise.race([res.json(),new Promise((_,reject)=>{timer=setTimeout(()=>{res._abort?.();reject(Error('Таймаут'));},7000);})]);
  }finally{clearTimeout(timer);}
}
// Адреса и контрольные суммы берём только с GitHub владельца.
// Сбой связи отличается от успешного ответа без новой версии.
async function check(current,request=rawFetch){
  let cause,seen=false;
  for(const url of manifests){
    try{
      const latest=parse(await requestManifest(url,request),current);
      if(latest)return latest;
      // Устаревший ответ CDN перепроверяем в API ветки.
      if(!url.includes('/releases/')){
        seen=true;
        if(url.includes('/contents/'))return null;
      }
    }catch(e){cause=e;}
  }
  if(seen)return null;
  throw Error('Не удалось проверить версию на GitHub. Повторим автоматически.',{cause});
}
function downloader(request=rawFetch,wait){
  return createDownloader(request,url=>[url],wait);
}
const download=downloader();
async function prepare(m,dir,notify,fetchFile=download){
  const safe=parse(m,'0.0.0');
  if(!safe)throw Error('Некорректная версия');
  const file=path.join(dir,'Hit-Update-'+safe.version+'-'+safe.sha256.slice(0,16)+'.exe');
  await fs.promises.mkdir(dir,{recursive:true});
  if(await matches(file,safe.sha256)&&(await fs.promises.stat(file)).size===safe.size){notify?.(1);return file;}
  await fs.promises.rm(file,{force:true});
  const urls=[...new Set([safe.url,...safe.mirrors])];
  let reason;
  for(const url of [...urls,urls[0]]){
    try{
      await fetchFile(url,file,notify,safe.sha256);
      if((await fs.promises.stat(file)).size!==safe.size||!(await matches(file,safe.sha256))){
        await fs.promises.rm(file,{force:true});throw Error('Неверная контрольная сумма');
      }
      notify?.(1);return file;
    }catch(e){
      if(e.code==='ENOSPC')throw Error('Для обновления нужно освободить место на диске');
      if(['EACCES','EPERM','EROFS'].includes(e.code))throw Error('Нет доступа к папке обновлений Hit');
      reason=e;
    }
  }
  throw Error('Загрузка прервалась. Попробуем снова с сохранённого места.',{cause:reason});
}
async function install(m,file,appDir,launch=spawn){
  if(!parse(m,'0.0.0')||!file||!(await matches(file,m.sha256))||(await fs.promises.stat(file)).size!==m.size)
    throw Error('Проверка обновления не пройдена. Запусти загрузку ещё раз.');
  await new Promise((ok,fail)=>{
    const child=launch(file,['/S'],{cwd:appDir,detached:true,stdio:'ignore',windowsHide:false});
    child.once('error',()=>fail(Error('Windows не запустила установщик. Проверь доступ к файлу и повтори.')));
    child.once('spawn',()=>{child.unref();ok();});
  });
}
module.exports={configured:()=>manifests.length>0,check,parse,newer,prepare,downloader,install};
