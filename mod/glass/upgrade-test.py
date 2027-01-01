"""Use two separate JVMs for the old and new profile, never a real game directory."""
import os,subprocess,tempfile,sys
from pathlib import Path
src=Path(__file__).resolve().parent
jdk=Path(os.environ['JAVA_HOME'])/'bin'
java=lambda name: jdk/(name+('.exe' if os.name=='nt' else ''))
old=Path(sys.argv[1]).resolve()
new=src.parents[1]/'launcher/src/assets/studio'/old.name
with tempfile.TemporaryDirectory() as work:
    subprocess.run([java('javac'),'-proc:none','-encoding','UTF-8','--release','21','-cp',old,
        '-d',work,src/'benchmark/UpgradeTest.java',src/'test/FabricLoader.java',src.parent/'north/test/BladeScreen.java',src.parent/'north/test/GameDoubles.java'],check=True)
    for mode in ('default','off'):
        home=Path(work)/mode
        home.mkdir()
        for phase,jar in [('create',old),('load',new)]:
            subprocess.run([java('java'),'-Duser.home='+str(home),'-Djava.awt.headless=true','-Xverify:all',
                '-cp',work+os.pathsep+str(jar),'dev.mog.client.core.UpgradeTest',phase,mode],check=True,cwd=home)
