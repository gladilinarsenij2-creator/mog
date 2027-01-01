"""Rebuild North on the included Hit Studio jars (JDK 25, Python 3.10+).
No downloads, Minecraft account or changes to local game directories."""
import os, subprocess, tempfile, zipfile
from pathlib import Path
src = Path(__file__).resolve().parent
launcher = src.parents[1] / 'launcher' / 'src'
jdk = Path(os.environ['JAVA_HOME']) / 'bin' if os.getenv('JAVA_HOME') else Path()
def run(tool, *args):
    subprocess.run([str(jdk / (tool + ('.exe' if os.name == 'nt' else ''))), *args], check=True)
def build(ver, helper):
    jar = launcher / 'assets' / 'studio' / ('moglauncher-client-' + ver + '.jar')
    with tempfile.TemporaryDirectory(dir=jar.parent) as temp:
        dest=Path(temp)
        core=dest/'dev/mog/client/core'
        run('javac','-proc:none','-encoding','UTF-8','--release','21','-cp',jar,'-d',dest,
            *(src / (n+'.java') for n in ('Expedition','Loadout','NorthFX','SeasonMenu')),
            src/'ReviewFx.java', src/'Labels.java',src.parent/'glass'/'GlassPrefs.java')
        with zipfile.ZipFile(jar) as old:
            menus=[old.extract('dev/mog/client/core/'+n+'Gui.class',dest) for n in ('Title','Pause')]
            run('java','-cp',helper,'MenuHooks',*menus)
            patches={p.relative_to(dest).as_posix():p.read_bytes() for p in core.glob('*.class')}
            for key,source in [('winter','valley'),('atlas','seasons')]:
                patches['assets/moglauncher/textures/north/'+key+'.png']=(launcher/'ui'/(source+'.png')).read_bytes()
            new=dest/'release.jar'
            with zipfile.ZipFile(new,'w',zipfile.ZIP_DEFLATED) as out:
                for n in old.namelist():
                    if n not in patches:out.writestr(n,old.read(n))
                for n,data in patches.items():out.writestr(n,data)
        with zipfile.ZipFile(new) as chk:
            assert not chk.testzip() and len(chk.namelist())==len(set(chk.namelist()))
        new.replace(jar)
        print(ver,'OK',flush=True)
if __name__=='__main__':
    with tempfile.TemporaryDirectory() as helper:
        run('javac','-encoding','UTF-8','-d',helper,src/'MenuHooks.java')
        for v in ('26.2','26.3','1.21.11'):build(v,helper)

    import sys
    subprocess.run([sys.executable,src.parent/'glass'/'build.py'],check=True)
