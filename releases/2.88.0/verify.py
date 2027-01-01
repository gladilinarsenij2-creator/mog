"""Reproduce the two signed-off artifacts without executing any installer code.
source.map.json contains [output offset, original source, length] for uncompressed
ZIP entries already present in resources/app.asar or the existing repository.
All other bytes come verbatim from source.000 and source.001.
"""
import hashlib,json,os,shutil,subprocess,sys,zipfile
from pathlib import Path
here=Path(__file__).resolve().parent
repo=Path.cwd().resolve()
out=Path(sys.argv[1]).resolve()
out.mkdir(parents=True,exist_ok=True)
setup=out/'Hit-Launcher-Setup-2.88.0.exe'
source=out/'Hit-Launcher-2.88.0-source.zip'
def require(ok,name):
    if not ok:
        raise ValueError('Не прошла проверка '+str(name))
    print('OK',name,flush=True)
def digest(p):
    with p.open('rb') as f:
        return hashlib.file_digest(f,'sha256').hexdigest()
def combine(dest,name,count):
    with dest.open('xb') as f:
        for i in range(count):
            with (here/(name+'.'+str(i).zfill(3))).open('rb') as src:
                shutil.copyfileobj(src,f)
combine(setup,'setup',94)
require(setup.stat().st_size==295293514 and digest(setup)=='1898e97b774a99f3b31926eb54c1a3f81dde690c7896e22d5df4c06267ea3382',setup.name)
info=json.loads((here/'latest.json').read_text())
require(info['version']=='2.88.0' and info['url']=='https://github.com/gladilinarsenij2-creator/mog/releases/download/v2.88.0/'+setup.name and info['size']==setup.stat().st_size and info['sha256']==digest(setup),'latest.json')
exe=shutil.which('7zz') or shutil.which('7z')
subprocess.run([exe,'x','-y','-o'+str(out/'extract'),str(setup),'resources/app.asar'],check=True)
asar=out/'extract/resources/app.asar'
require(digest(asar)=='68ebd2e1760bdbb4c921d9cf6ac6833e2656ddc6ea755fa6dc46dcb4a20f2a91','app.asar')
literal=out/'source.literal'
combine(literal,'source',2)
require(digest(literal)=='a2675e5fc8f125c1d2be68090107208efeaa6f3f7a8e62e517c364d5b35bf373','source.literal')
layout=here/'source.map.json'
require(digest(layout)=='1f37cb27a8997782f6d95cdc41710e70d37d5c28764e1565cb7bf43ed80ef3e6','source.map.json')
with source.open('xb') as z,asar.open('rb') as app,literal.open('rb') as rest:
    for at,ref,size in json.loads(layout.read_text()):
        if at<z.tell() or size<=0:raise ValueError('offset')
        z.write(rest.read(at-z.tell()))
        if type(ref) is int:
            app.seek(ref)
            data=app.read(size)
        else:
            p=(repo/ref).resolve()
            if not p.is_relative_to(repo) or p.parts[len(repo.parts)] not in ('gen','launcher','mod'):
                raise ValueError('path')
            data=p.read_bytes()
        if len(data)!=size:raise ValueError('length')
        z.write(data)
    shutil.copyfileobj(rest,z)
require(source.stat().st_size==103054169 and digest(source)=='ce368c2799fdcbfab70e659e7114261e47c7e806fbe34fda857cb019a19ce4c3',source.name)
with zipfile.ZipFile(source) as z:
    require(z.testzip() is None and len(z.namelist())==752,'source ZIP')
    for item in z.infolist():
        k=Path(item.filename)
        if k.is_absolute() or '..' in k.parts or k.parts[0] not in {'launcher','mod','docs','gen','README.md','ARCHITECTURE.md','.gitignore','release.sh','.github'}:
            raise ValueError('source path')
    z.extractall(out/'source')
for name in ['latest.json','RELEASE.md','SHA256SUMS.txt','FRIENDS.md']:
    shutil.copyfile(here/name,out/name)
subprocess.run(['sha256sum','-c','SHA256SUMS.txt'],cwd=out,check=True)
