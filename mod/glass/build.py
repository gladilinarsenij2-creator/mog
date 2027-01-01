"""Install Glass into Hit Studio artifacts. Uses only Python 3 and JDK 25."""
import os,subprocess,tempfile,zipfile
from pathlib import Path
src=Path(__file__).resolve().parent
launcher=src.parents[1]/'launcher'/'src'
jdk=Path(os.environ['JAVA_HOME'])/'bin' if os.getenv('JAVA_HOME') else Path()
def run(cmd,*a):
    subprocess.run([jdk/(cmd+('.exe' if os.name=='nt' else '')),*a],check=True)
def module_labels(content):
    # Replace complete CONSTANT_Utf8 entries, preserving names, IDs and pool indices.
    def utf8(s):
        data=s.encode('utf-8')
        return bytes([1])+len(data).to_bytes(2,'big')+data
    for old,new in [
        ('Круг вокруг соперника по центру тела, размером с хитбокс, как в Pulse. При ударе вспыхивает',
         'Кольцо по ширине цели вспыхивает при попадании'),
        ('Карточка цели: ник, здоровье, предмет в руке и броня соперника, как в новом Pulse',
         'Показывает ник, здоровье, предмет в руке и броню соперника')]:
        content=content.replace(utf8(old),utf8(new))
    if b'Pulse' in content:
        raise ValueError('Неизвестный вариант описания модуля')
    return content

def build(ver,helper):
    jar=launcher/'assets'/'studio'/('moglauncher-client-'+ver+'.jar')
    with tempfile.TemporaryDirectory(dir=jar.parent) as tmp:
        d=Path(tmp)
        run('javac','-proc:none','--release','21','-encoding','UTF-8','-d',d,'-cp',jar,
            src.parent/'north'/'SeasonMenu.java',
            *(p for p in src.glob('Glass*.java') if p.name!='GlassHooks.java'))
        with zipfile.ZipFile(jar) as old:
            files=[old.extract('dev/mog/client/core/'+i+'.class',d) for i in ['PulseGui','Brand','Plates','Labels','TitleGui','PauseGui','Expedition','Loadout']]
            files.append(d/'dev/mog/client/core/SeasonMenu.class')
            files.append(old.extract('dev/mog/client/mixin/StudioTick.class',d))
            run('java','-cp',helper,'GlassHooks',*files)
            patches={p.relative_to(d).as_posix():p.read_bytes() for p in d.rglob('*.class')}
            modules='dev/mog/client/core/Modules.class'
            patches[modules]=module_labels(old.read(modules))
            patches['assets/moglauncher/textures/north/eclipse.png']=(launcher/'ui/eclipse.png').read_bytes()
            patches['assets/hit/glass/hit-prism.png']=(launcher/'ui/hit-prism.png').read_bytes()
            patches['assets/hit/glass/inter.ttf']=(launcher/'ui/fonts/Inter.ttf').read_bytes()
            for name in ['frostblade','wisp','hit-winter']:
                img=launcher/'ui'/(name+'.png')
                if img.exists():patches['assets/hit/glass/'+img.name]=img.read_bytes()
            new=d/'updated.jar' 
            with zipfile.ZipFile(new,'w',zipfile.ZIP_DEFLATED) as out:
                for n in old.namelist():
                    if n not in patches and not n.startswith('dev/mog/client/core/Glass'):out.writestr(n,old.read(n))
                for n,data in patches.items():out.writestr(n,data)
        with zipfile.ZipFile(new) as chk:
            assert chk.testzip() is None and len(set(chk.namelist()))==len(chk.namelist())
        new.replace(jar);print('Glass',ver,'OK',flush=True)
if __name__=='__main__':
    with tempfile.TemporaryDirectory() as h:
        run('javac','-encoding','UTF-8','-d',h,src/'GlassHooks.java')
        for v in ['26.2','26.3','1.21.11']:build(v,h)
