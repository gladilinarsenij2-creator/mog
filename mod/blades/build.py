"""Install the Hit workbench in Studio jars after the glass overlay. Python 3 and JDK 25."""
import os,subprocess,tempfile,zipfile
from pathlib import Path
src=Path(__file__).resolve().parent
output=Path(os.environ.get('HIT_BLADE_DIR',src.parents[1]/'launcher/src/assets/studio')).resolve()
jdk=Path(os.environ['JAVA_HOME'])/'bin' if os.getenv('JAVA_HOME') else Path()
def run(cmd,*a):
    subprocess.run([jdk/(cmd+('.exe' if os.name=='nt' else '')),*a],check=True)
def build(ver,helper):
    jar=output/('moglauncher-client-'+ver+'.jar')
    with tempfile.TemporaryDirectory(dir=jar.parent) as tmp:
        d=Path(tmp)
        run('javac','-proc:none','--release','21','-encoding','UTF-8','-d',d,'-cp',jar,
            src/'test/Quaternionf.java',src/'test/BladeScreen.java', *(p for p in src.glob('*.java') if p.name!='BladeHooks.java'))
        prefix='dev/mog/client/core/'
        with zipfile.ZipFile(jar) as old:
            files=[old.extract(prefix+i+'.class',d) for i in ['BladeScreen','Features']]
            run('java','-cp',str(helper)+os.pathsep+str(jar),'BladeHooks',*files)
            patches={p.relative_to(d).as_posix():p.read_bytes() for p in (d/'dev').rglob('*.class')}
            new=d/'updated.jar'
            with zipfile.ZipFile(new,'w',zipfile.ZIP_DEFLATED) as out:
                for n in old.namelist():
                    if n not in patches and not n.startswith((prefix+'BladeDesk',prefix+'BladeSteel')):out.writestr(n,old.read(n))
                for n,data in patches.items():out.writestr(n,data)
        with zipfile.ZipFile(new) as chk:
            assert chk.testzip() is None and len(set(chk.namelist()))==len(chk.namelist())
            assert 'org/joml/Quaternionf.class' not in chk.namelist()
            assert b'BladeDesk' in chk.read(prefix+'BladeScreen.class')
            assert b'SwordFrames' in chk.read(prefix+'Features.class')
        new.replace(jar);print('Мастерская',ver,'OK',flush=True)
if __name__=='__main__':
    with tempfile.TemporaryDirectory() as h:
        run('javac','-encoding','UTF-8','-d',h,src/'BladeHooks.java')
        for v in ['26.2','26.3','1.21.11']:build(v,h)
