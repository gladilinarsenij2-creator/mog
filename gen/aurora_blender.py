"""Hit • original bevelled 3D accessories for the home scene, Blender 4.x."""
import bpy,math,sys
from math import radians as R
from pathlib import Path
from mathutils import Vector
dst=Path(__file__).resolve().parent.parent/'launcher/src/ui'
bpy.ops.wm.read_factory_settings(use_empty=True)
sc=bpy.context.scene
sc.render.engine='CYCLES';sc.cycles.use_denoising=False;sc.cycles.samples=52;sc.cycles.max_bounces=4
sc.render.film_transparent=True
sc.render.image_settings.file_format='PNG';sc.render.image_settings.color_mode='RGBA'
sc.view_settings.view_transform='AgX';sc.view_settings.look='AgX - Medium High Contrast'
sc.world=bpy.data.worlds.new("Sky");sc.world.use_nodes=True
sc.world.node_tree.nodes.get('Background').inputs[0].default_value=(.24,.39,.61,1)
def mat(name,c,m=.4,r=.28,emit=0):
 a=bpy.data.materials.new(name);a.use_nodes=True;p=a.node_tree.nodes.get('Principled BSDF')
 v=tuple((x/255)**2.2 for x in bytes.fromhex(c))+(1,)
 p.inputs['Base Color'].default_value=v;p.inputs['Metallic'].default_value=m;p.inputs['Roughness'].default_value=r
 p.inputs['Emission Color'].default_value=v;p.inputs['Emission Strength'].default_value=emit
 return a
mid=mat("Titanium","39426B",.82);edge=mat("Ice","C3F7FC",.48);glow=mat('Aurora','52ffff',.28,.19,1.3)
sky=mat("Lapis","4330BC",.55);gold=mat('Champagne','ffb656',.63);dark=mat("Carbon","121329",.65)
cyan=mat('Crystal','109bb7',.65);pearl=mat('Porcelain','e8ecff',.4);violet=mat('Violet','934bfe',.4,.22,.21)
def light(loc,col,power,sz):
 bpy.ops.object.light_add(type='AREA',location=loc);l=bpy.context.object;l.data.color=col;l.data.energy=power;l.data.size=sz
 l.rotation_euler=(-l.location).to_track_quat('-Z','Y').to_euler()
light((-4,-5,9),(.87,.94,1),1180,5)
light((1,5,4),(.31,.77,1),1580,4)
light((4,-4,-1),(1,.58,.41),570,4)
light((-5,-3,-5),(.34,.55,1),520,5)
bpy.ops.object.camera_add(location=(0,-18,0));cam=bpy.context.object;cam.rotation_euler=(R(90),0,0);cam.data.type='ORTHO';sc.camera=cam
def group():
 obj=bpy.data.objects.new('pivot',None);sc.collection.objects.link(obj);return obj
def block(x,y,z,w,d,h,material,bevel=.025,angle=0):
 bpy.ops.mesh.primitive_cube_add(size=1,location=(x,y,z));o=bpy.context.object
 o.dimensions=(w,d,h);bpy.ops.object.transform_apply(location=False,rotation=False,scale=True)
 o.parent=root;o.rotation_euler[1]=R(angle);o.data.materials.append(material)
 if bevel:
  mod=o.modifiers.new('Polished edge','BEVEL');mod.width=bevel;mod.segments=2
  o.modifiers.new('Normals','WEIGHTED_NORMAL')
 return o
def render(file,w,h,size,rot):
 root.rotation_euler=tuple(R(i) for i in rot)
 sc.render.resolution_x=w;sc.render.resolution_y=h;sc.render.resolution_percentage=100
 cam.data.ortho_scale=size;sc.render.filepath=str(dst/file);bpy.ops.render.render(write_still=True)
root=group()
# Cold-forged, point down. Counter-coloured stepped fuller and guard.
block(0,0,-1.34,.68,.28,4.35,dark)
for x in [-1,1]:
 block(x*.243,-.115,-1.31,.203,.18,4.27,edge if x<0 else cyan)
 block(x*.164,-.21,-1.19,.068,.025,4.05,glow if x<0 else edge,.009)
block(0,-.153,-1.37,.258,.108,4.18,cyan)
block(-.048,-.22,-1.58,.075,.038,3.8,glow)
for i in range(3):block(0,0,-3.56-i*.116,.54-i*.18,.22,.2,cyan if i==0 else edge)
block(0,0,2.073,.32,.32,1.95,dark)
for i in range(6):block(0,0,1.36+i*.25,.395,.4,.15,mid if i%2 else sky,.025,-11)
for z in [1.32,2.85,3.08]:block(0,0,z,.51,.51,.15,gold if z!=3.08 else cyan)
block(0,0,3.45,.64,.56,.64,mid,.052,45)
block(0,-.28,3.45,.39,.12,.39,gold,.024,45)
block(0,-.36,3.45,.25,.12,.25,glow,.021,45)
for s in [-1,1]:
 for i in range(5):
  x=s*(.22+i*.262);z=.94-(i*.145 if i<4 else .34)
  block(x,0,z,.316,.442,.53 if i<4 else .74,mid,.029)
  block(x,-.202,z,.27,.12,.33 if i!=4 else .51,cyan if i!=4 else gold,.02)
  block(x,-.209,z+.2,.275,.167,.089,edge,.01)
block(0,0,.94,1.01,.54,1.01,mid,.07,45)
block(0,-.29,.94,.73,.11,.73,gold,.045,45)
block(0,-.363,.94,.52,.11,.52,dark,.02,45)
block(0,-.45,.94,.34,.2,.34,glow,.04,45)
render('frostblade.png',416,820,8.35,(9,0,-22))
for o in root.children:o.hide_render=True
root=group()
block(0,0,0,2.07,1.77,1.93,sky,.18)
block(0,-.52,0,2.13,.91,1.82,violet,.11)
block(0,-.622,-.1,2.02,.92,1.47,pearl,.12)
block(0,-.785,-.02,1.77,.86,1.1,dark,.12)
for sign in [-1,1]:
 block(.4*sign,-1.217,-.04,.21,.08,.51,glow,.04)
 block(1.05*sign,0,.06,.22,1.38,.8,gold,.056)
 block(1.22*sign,-.05,-.015,.255,.99,.555,mid,.04)
 block(sign*.665,0,1.02,.56,.75,.49,sky,.061,sign*12)
 block(sign*.729,0,1.37,.381,.44,.261,violet,.05,sign*14)
 block(sign*1.54,0,-.021,.76,.53,.26,edge,.045,-28*sign)
 block(sign*1.84,.01,.247,.62,.49,.25,edge,.04,-28*sign)
 block(sign*1.55,0,-.325,.43,.48,.22,pearl,.04,-28*sign)
block(0,-.922,.73,.406,.23,.406,gold,.04,45)
block(0,-1.05,.73,.23,.17,.23,glow,.025,45)
block(0,0,-1.02,1.18,1.33,.266,mid)
block(0,0,-1.22,.7,.84,.21,glow,.058)
render('wisp.png',524,416,4.58,(14,-10,24))
