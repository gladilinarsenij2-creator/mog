import os,json
import subprocess,zipfile,pathlib
P=pathlib.Path
jdk=next(P('work').glob('jdk-25*/bin')).resolve()
def run(tool,*args):subprocess.run([jdk/(tool+'.exe'),*args],check=True)
run('javac','-d','work','work/aura/Extend.java')
run('java','work/aura/MakeMasks.java','work/aura-masks')
for v in ['26.2','26.3','1.21.11']:
 base=P(f'work/base-moglauncher-client-{v}.jar')
 out=P('work/aura-build'+v)
 game=P(os.environ["APPDATA"])/".moglauncher"
 mc=game/f"versions/{v}/{v}.jar" if v!="1.21.11" else next((game/"instances/fabric-1.21.11/.fabric/remappedJars").rglob("client-intermediary.jar"))
 out.mkdir(exist_ok=True)
 api=P('work/aura/GameApi.in').read_text('utf8')
 if v=="1.21.11":
  for a,b in zip("client.Minecraft world.entity.player.Player getInstance .player isInvisibleTo getTeam getPlayerPrefix getConnection getPlayerInfo getUUID getTabListDisplayName getResourcePackDirectory getResourcePackRepository .reload() getSelectedIds getAvailableIds setSelected reloadResourcePacks".split(),"class_310 class_1657 method_1551 .field_1724 method_5756 method_5781 method_1144 method_1562 method_2871 method_5667 method_2971 method_1479 method_1520 .method_14445() method_29210 method_29206 method_14447 method_1521".split()):api=api.replace(a,b)
  api=api.replace("getFps","method_47599").replace("Minecraft","class_310").replace("Player p","class_1657 p")
 (out/'GameApi.java').write_text(api,'utf8')
 libs=[p for p in (game/'libraries').rglob('*.jar') if p.name.startswith(('brigadier-','authlib-','datafixerupper-','guava-','fastutil-','jspecify-'))]
 run('javac','-proc:none','--release' ,'21','-encoding','UTF-8','-cp',';'.join(map(str,[base,mc,*libs])),'-d',out,out/'GameApi.java',*[p for p in P('work/aura').glob('*.java') if p.name not in ('Extend.java','MakeMasks.java')])
 run('java','-cp','work;'+str(base),'Extend','work/raw'+v,out)
 dest=P(f'work/HitAura-{v}.jar')
 with zipfile.ZipFile(base) as z,zipfile.ZipFile(dest,'w',zipfile.ZIP_DEFLATED) as f:
  packs=json.loads(P('work/verified-packs.json').read_text())[v]
  f.writestr('hit-packs.txt','\n'.join(i['url']+' '+i['hashes']['sha512']+' '+str(i['size'])+' Hit-'+v+'-'+i['id']+'.zip' for i in packs))
  for mask in P('work/aura-masks').glob('*.png'):f.write(mask,'hitfx/'+mask.name)
  patches={p.relative_to(out).as_posix():p.read_bytes() for p in out.rglob('*.class')}
  for name in z.namelist():f.writestr(name,patches.pop(name,z.read(name)))
  for name,b in patches.items(): f.writestr(name,b)
 with zipfile.ZipFile(base) as z,zipfile.ZipFile(dest) as f:
  assert f.testzip()==None
  print(v,[i for i in z.namelist() if z.read(i)!=f.read(i)],flush=True)


