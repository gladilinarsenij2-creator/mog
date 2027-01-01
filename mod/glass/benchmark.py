"""Headless Java UI timing. The counter sees real PNGs, not native GPU time."""
import os,subprocess,tempfile,sys
from pathlib import Path
src=Path(__file__).resolve().parent
jdk=Path(os.environ['JAVA_HOME'])/'bin'
java=lambda name: jdk/(name+('.exe' if os.name=='nt' else ''))
jar=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else src.parents[1]/'launcher/src/assets/studio/moglauncher-client-26.2.jar'
with tempfile.TemporaryDirectory() as work:
    subprocess.run([java('javac'),'-proc:none','-encoding','UTF-8','--release','21','-cp',jar,
        '-d',work,src/'benchmark/MenuTime.java',src/'test/FabricLoader.java',src.parent/'north/test/BladeScreen.java',src.parent/'north/test/GameDoubles.java'],check=True)
    subprocess.run([java('java'),'-Duser.home='+work,'-Djava.awt.headless=true','-XX:ActiveProcessorCount=2','-Xms256m','-Xmx512m','-Dhit.cold='+os.getenv('HIT_COLD','false'),
        '-cp',work+os.pathsep+str(jar),'dev.mog.client.core.MenuTime'],check=True,cwd=work)
