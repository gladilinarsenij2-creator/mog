from pathlib import Path
import tempfile, os, subprocess
from build import src,output,jdk,run
for v in ('1.21.11','26.2','26.3'):
    jar=output/('moglauncher-client-'+v+'.jar')
    with tempfile.TemporaryDirectory() as work:
        run('javac','-proc:none','-encoding','UTF-8','--release','21','-cp',jar,
            '-d',work,*(src/'test').glob('*.java'),src.parent/'glass/test/FabricLoader.java')
        binary='java.exe' if os.name=='nt' else 'java'
        java=Path(os.environ['JAVA21_HOME'])/'bin'/binary if v=='1.21.11' and 'JAVA21_HOME' in os.environ else jdk/binary
        subprocess.run([str(java),'-Duser.home='+work,'-Djava.awt.headless=true','-Xverify:all','-cp',work+os.pathsep+str(jar),
                        'dev.mog.client.core.BenchTest',v],check=True,cwd=work)
