'use strict';
const fs=require('node:fs'),path=require('node:path');
const crypto=require('node:crypto');
const {execFileSync}=require('node:child_process');
const prefix=Buffer.from('hit-studio/license/device/v1\0');
let memo;

/** Идентификатор установки ОС читается только по запросу или при проверке привязанного ключа. */
function device(){
  if(memo)return memo;
  const run=(file,args)=>execFileSync(file,args,{encoding:'utf8',timeout:2500,windowsHide:true,stdio:['ignore','pipe','ignore']});
  let id;
  try{
    if(process.platform==='win32'){
      const reg=path.join(process.env.SystemRoot||'C:\\Windows','System32','reg.exe');
      id=run(reg,['query','HKLM\\SOFTWARE\\Microsoft\\Cryptography','/v','MachineGuid','/reg:64']).match(/MachineGuid\s+REG_SZ\s+([a-f0-9-]+)/i)?.[1];
    }else if(process.platform==='darwin'){
      id=run('/usr/sbin/ioreg',['-rd1','-c','IOPlatformExpertDevice']).match(/"IOPlatformUUID"\s*=\s*"([a-f0-9-]+)"/i)?.[1];
    }else if(process.platform==='linux')id=fs.readFileSync('/etc/machine-id','utf8').trim();
  }catch{}
  if(!/^[a-f0-9-]{32,40}$/i.test(id||''))throw Error('Не удалось получить код установки ОС');
  return memo=crypto.createHash('sha256').update(prefix).update(id.toLowerCase()).digest('hex').slice(0,32);
}

function issue(data,deviceId,privateKey){
  if(!/^[a-f0-9]{32}$/i.test(deviceId)||data.length!==8)throw Error('Неверный код устройства');
  const body=Buffer.concat([data,Buffer.from(deviceId,'hex')]);
  const sig=crypto.sign(null,Buffer.concat([prefix,body]),privateKey);
  return 'HIT1-'+Buffer.concat([body,sig]).toString('base64url');
}

function verify(key,publicKey,current=device){
  if(!/^HIT1-[\w-]{118}$/.test(key))return null;
  const bytes=Buffer.from(key.slice(5),'base64url');
  const body=bytes.subarray(0,24);
  if(!crypto.verify(null,Buffer.concat([prefix,body]),publicKey,bytes.subarray(24)))return null;
  if(body.subarray(8).toString('hex')!==current())return null;
  return body.subarray(0,8);
}
module.exports={device,issue,verify};
