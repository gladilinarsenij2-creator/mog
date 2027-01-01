import math, sys
from PIL import Image, ImageDraw
def load(n):
    Q=[]
    for l in open(f"models/{n}.mogm"):
        p=l.split()
        if len(p)<14: continue
        v=list(map(float,p[1:13])); Q.append(([(v[i],v[i+1],v[i+2]) for i in (0,3,6,9)],'#'+p[13][2:]))
    return Q
def icon(n, yawd, out):
    S=4; W=160*S; Q=load(n); yaw=math.radians(yawd); pit=math.radians(18)
    def pr(p):
        x,y,z=p; z=-z
        x2=x*math.cos(yaw)-z*math.sin(yaw); z2=x*math.sin(yaw)+z*math.cos(yaw)
        return x2, y*math.cos(pit)-z2*math.sin(pit), y*math.sin(pit)+z2*math.cos(pit)
    S2=[]
    for pts,c in Q:
        P=[pr(p) for p in pts]; S2.append((sum(p[2] for p in P)/4,P,c))
    xs=[p[0] for _,P,_ in S2 for p in P]; ys=[p[1] for _,P,_ in S2 for p in P]
    cx=(min(xs)+max(xs))/2; cy=(min(ys)+max(ys))/2; sc=W*0.84/max(max(xs)-min(xs),max(ys)-min(ys))
    im=Image.new('RGBA',(W,W),(0,0,0,0)); d=ImageDraw.Draw(im)
    for _,P,c in sorted(S2,key=lambda s:-s[0]):
        d.polygon([(W/2+(p[0]-cx)*sc, W/2-(p[1]-cy)*sc) for p in P], fill=c)
    im.resize((160,160),Image.LANCZOS).save(out)
for n in ['witch_hat','cowboy_hat','beanie','mouse_ears','top_hat']: icon(n,30,f'/home/claude/MogLauncher/src/ui/cos/{n}.png')
for n in ['bat_wings','demon_wings','butterfly_wings','katana','backpack']: icon(n,200,f'/home/claude/MogLauncher/src/ui/cos/{n}.png')
