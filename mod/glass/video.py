"""Generate a silent, 30 fps preview of the menu. Run from source with JDK 25 and FFmpeg.
Simulation uses a fixed clock in isolated test classes. The distributed JARs are never modified."""
from pathlib import Path
import tempfile, os, subprocess, sys
from build import src,launcher,jdk,run
jar=Path(os.environ.get('HIT_DEMO_JAR',launcher/'assets'/'studio'/'moglauncher-client-26.2.jar')).resolve()
output=Path(sys.argv[1] if len(sys.argv)>1 else 'Hit-Menu.mp4').resolve()
with tempfile.TemporaryDirectory() as work:
    tmp=Path(work)
    code=[]
    for name in ['GlassFront','GlassMenu','GlassArt','GlassPortrait','SeasonMenu']:
        source=(src if name!='SeasonMenu' else src.parent/'north')/(name+'.java')
        copy=tmp/source.name
        copy.write_text(source.read_text(encoding="utf-8").replace('System.nanoTime()', 'MenuFilm.now'),encoding="utf-8")
        code.append(copy)
    run('javac','-proc:none','-encoding','UTF-8','--release','21','-cp',jar,
        '-d',tmp,*code,*(src/'test').glob('*.java'),src.parent/'north/test/BladeScreen.java',src.parent/'north/test/GameDoubles.java')
    binary='java.exe' if os.name=='nt' else 'java'
    with subprocess.Popen([str(jdk/binary),'-Xmx384m','-Duser.home='+work,'-Djava.awt.headless=true','-cp',work+os.pathsep+str(jar),
        'dev.mog.client.core.MenuFilm'],cwd=tmp,stdout=subprocess.PIPE) as frames:
        subprocess.run(['ffmpeg','-hide_banner','-loglevel','error','-y','-f','rawvideo','-s','1280x720','-pix_fmt','bgra','-r','30','-i','-',
            '-an','-vcodec','libx264','-threads','3','-preset','veryfast','-crf','15','-pix_fmt','yuv420p','-movflags','+faststart',output],
            stdin=frames.stdout,check=True)
        if frames.wait():raise SystemExit('Preview failed')
print('TITLE VIDEO PASS')
