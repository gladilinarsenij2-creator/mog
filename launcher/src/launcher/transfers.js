'use strict';
const fs=require('node:fs'),path=require('node:path'),crypto=require('node:crypto');
const {pipeline}=require('node:stream/promises');
const {Readable,Transform}=require('node:stream');

async function matches(file,want){
  if(!want)return fs.existsSync(file);
  const algo=({40:'sha1',64:'sha256',128:'sha512'})[want.length];
  if(!algo || !/^[0-9a-f]+$/i.test(want))throw Error('Неверная контрольная сумма');
  try{
    const hash=crypto.createHash(algo);
    for await(const data of fs.createReadStream(file))hash.update(data);
    return hash.digest('hex')===want.toLowerCase();
  }catch(e){if(e.code==='ENOENT')return false;throw e;}
}

/** Один писатель на путь. Докачка только с известным хешем, даже если изменилось зеркало. */
function createDownloader(request,candidates,wait=ms=>new Promise(r=>setTimeout(r,ms))){
  const jobs=new Map();
  async function transfer(url,file,notify,want) {
    await fs.promises.mkdir(path.dirname(file),{recursive:true});
    const tmp=file+'.'+crypto.createHash('sha256').update(want||url).digest('hex').slice(0,20)+'.part';
    let why;
    for(const source of candidates(url)){
      let idle,res;
      try{
        const offset=want && fs.existsSync(tmp)?fs.statSync(tmp).size:0;
        if(offset && await matches(tmp,want)){await fs.promises.rename(tmp,file);return file;}
        res=await request(source,{timeout:20000,headers:offset?{Range:'bytes='+offset+'-'}:{}});
        if(res.status===416){fs.rmSync(tmp,{force:true});throw Error('Повторная загрузка целиком');}
        if(!res.ok)throw Error('HTTP '+res.status);
        const resume=res.status===206;
        const range=/^bytes (\d+)-(\d+)\/(\d+)$/.exec(res.headers.get('content-range')||'');
        if(resume&&(!range || !offset || +range[1]!==offset || +range[2]>=+range[3] || res.headers.get('content-encoding'))){
          fs.rmSync(tmp,{force:true});throw Error('Сервер прислал неверную часть файла');
        }
        let done=resume?offset:0;
        const size=resume?Number(range[3]):res.headers.get('content-encoding')?0:Number(res.headers.get('content-length'));
        const reset=()=>{clearTimeout(idle);idle=setTimeout(()=>res._abort?.(),20000);};
        reset();
        const meter=new Transform({transform(chunk,enc,next){
          done+=chunk.length;reset();
          if(size&&notify)notify(Math.min(1,done/size));
          next(null,chunk);
        }});
        await pipeline(Readable.fromWeb(res.body),meter,fs.createWriteStream(tmp,{flags:resume?'a':'w'}));
        if(!done || size&&done!==size)throw Error('Обрыв загрузки');
        if(want && !await matches(tmp,want)){
          fs.rmSync(tmp,{force:true});throw Error('Не совпала контрольная сумма '+path.basename(file));
        }
        await fs.promises.rename(tmp,file);
        return file;
      }catch(e){
        res?._abort?.();
        why=e;
        await wait(350);
      }finally{clearTimeout(idle);}
    }
    throw why||Error('Нет адреса загрузки');
  }
  return function download(url,dest,notify,want){
    const file=path.resolve(dest),key=process.platform==='win32'?file.toLowerCase():file;
    const active=jobs.get(key);
    if(active) {
      if(active.url===url && active.want===want)return active.promise;
      return Promise.reject(Error('Файл уже загружается из другого источника: '+path.basename(file)));
    }
    const promise=transfer(url,file,notify,want).finally(()=>jobs.delete(key));
    jobs.set(key,{url,want,promise});return promise;
  };
}

function artifacts(libraries,platform=process.platform,arch=process.arch,release=require('node:os').release()) {
  const os={darwin:'osx',linux:'linux',win32:'windows'}[platform];
  const cpu=arch==='x64'?'amd64':arch==='ia32'?'x86':arch==='arm64'?'aarch64':arch;
  const out=new Map();
  for(const lib of libraries){
    let allowed=!lib.rules;
    for(const rule of lib.rules||[]){
      const r=rule.os;
      if(r?.name && r.name!==os || r?.arch && ![arch,cpu].includes(r.arch))continue;
      if(r?.version && !new RegExp(r.version).test(release))continue;
      if(Object.values(rule.features||{}).some(Boolean))continue;
      allowed=rule.action==='allow';
    }
    if(!allowed)continue;
    const classifier=lib.natives?.[os]?.replace('$'+'{arch}',arch==='ia32'?'32':'64');
    for(const a of [lib.downloads?.artifact,lib.downloads?.classifiers?.[classifier]]){
      if(!a)continue;
      if(!a.path || /(^|[\\/])\.\.([\\/]|$)|[:\\]|^\//.test(a.path))throw Error('Неверный путь библиотеки');
      const native=/-natives-(?:windows|linux|macos|osx)(?:-(x86|arm64|arm32|x64))?\.jar$/i.exec(a.path);
      if(native && ({x86:'ia32',arm64:'arm64',arm32:'arm',x64:'x64'})[native[1]||'x64']!==arch)continue;
      out.set(a.path,a);
    }
  }
  return Array.from(out.values());
}
module.exports={createDownloader,matches,artifacts};
