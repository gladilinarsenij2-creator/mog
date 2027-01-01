'use strict';
// Оформление ресурсов не подписанного дистрибутива Electron до создания установщика.
const fs=require('node:fs'),path=require('node:path'),r=require('resedit'),assert=require('node:assert/strict');
const version=require('../package.json').version;
const major=version.split('.').map(Number);
const file=process.argv[2];
const original=fs.readFileSync(file);
const exe=r.NtExecutable.from(original), rs=r.NtExecutableResource.from(exe);
const group=rs.entries.find(e=>e.type===14);
const ico=r.Data.IconFile.from(fs.readFileSync(path.join(__dirname,'icon.ico')));
r.Resource.IconGroupEntry.replaceIconsForResource(rs.entries,group.id,group.lang,ico.icons.map(i=>i.data));
const [vi]=r.Resource.VersionInfo.fromEntries(rs.entries);
const [lng]=vi.getAllLanguagesForStringValues();
vi.setFileVersion(...major,0,lng.lang);vi.setProductVersion(...major,0,lng.lang);
vi.setStringValues(lng,{FileDescription:'Hit Launcher',CompanyName:'Hit Launcher',InternalName:'MogLauncher',OriginalFilename:'MogLauncher.exe',ProductName:'Hit Launcher',FileVersion:version,ProductVersion:version});
vi.outputToResourceEntries(rs.entries);
rs.outputResource(exe);
const out=Buffer.from(exe.generate()),result=r.NtExecutable.from(out);
const entries=r.NtExecutableResource.from(result).entries;
const updated=r.Resource.VersionInfo.fromEntries(entries)[0].getStringValues(lng);
assert.equal(updated.ProductVersion,version);assert.equal(updated.ProductName,'Hit Launcher');
assert.ok(entries.filter(e=>e.type===3).length>=ico.icons.length);
const len=buf=>buf.readUInt16LE(buf.readUInt32LE(60)+6);
const sections=buf=>{
 const pe=buf.readUInt32LE(60),s=pe+24+buf.readUInt16LE(pe+20);
 assert.equal(buf.readUInt16LE(pe+4),0x8664);
 const parts={};
 for(let i=0;i<len(buf);i++){
   const off=s+i*40,name=buf.toString('ascii',off,off+8).split('\0')[0];
   if(name==='.rsrc')continue;
   const start=buf.readUInt32LE(off+20);
   parts[name]=buf.subarray(start,start+buf.readUInt32LE(off+16));
 }
 return parts;
};
const before=sections(original),after=sections(out);
assert.ok(before['.text'].length>1024);assert.deepEqual(Object.keys(before),Object.keys(after));
for(const [k,v] of Object.entries(before))assert.ok(v.equals(after[k]),k);
fs.writeFileSync(file+'.new',out,{flag:'wx'});
fs.renameSync(file+'.new',file);
console.log('WIN64 PASS',updated.ProductName,version,ico.icons.length,'icons',Object.keys(before).length,'other sections verified');
