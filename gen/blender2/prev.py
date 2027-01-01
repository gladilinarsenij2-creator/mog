import sys, math
from PIL import Image, ImageDraw
def load(n):
    Q=[]
    for l in open(f"models/{n}.mogm"):
        p=l.split();
        if len(p)<14: continue
        v=list(map(float,p[1:13])); c=p[13]
        Q.append(([(v[i],v[i+1],v[i+2]) for i in (0,3,6,9)], '#'+c[2:]))
    return Q
def head(kind):
    # голова/тело как кубы (Minecraft: y вверх, z вперёд=-blender y)
    Q=[]
    def cube(x0,y0,z0,x1,y1,z1,col):
        P=[(x,y,z) for x in (x0,x1) for y in (y0,y1) for z in (z0,z1)]
        F=[(0,1,3,2),(4,6,7,5),(0,4,5,1),(2,3,7,6),(0,2,6,4),(1,5,7,3)]
        for f in F: Q.append(([P[i] for i in f],col))
    if kind=='hat': cube(-.25,0,-.25,.25,.5,.25,'#c49a6c')
    else: cube(-.25,-.75,-.125,.25,0.0,.125,'#2fa3a3')
    return Q
def render(names, kind, out):
    W=360; imgs=[]
    for n in names:
        im=Image.new('RGB',(W,W),'#1d1c24'); d=ImageDraw.Draw(im)
        Q=head(kind)+load(n)
        yaw=math.radians(35 if kind=='hat' else 160); pit=math.radians(20)
        def pr(p):
            x,y,z=p; z=-z
            x2=x*math.cos(yaw)-z*math.sin(yaw); z2=x*math.sin(yaw)+z*math.cos(yaw)
            y2=y*math.cos(pit)-z2*math.sin(pit); z3=y*math.sin(pit)+z2*math.cos(pit)
            return x2,y2,z3
        S=[]
        for pts,c in Q:
            P=[pr(p) for p in pts]; S.append((sum(p[2] for p in P)/4,P,c))
        S.sort(key=lambda s:-s[0])
        sc=120 if kind=='hat' else 110; oy=W*0.62 if kind=='hat' else W*0.35
        for _,P,c in S:
            d.polygon([(W/2+p[0]*sc, oy-p[1]*sc) for p in P], fill=c)
        d.text((6,6),n,fill='white'); imgs.append(im)
    out_im=Image.new('RGB',(W*len(imgs),W)); [out_im.paste(im,(i*W,0)) for i,im in enumerate(imgs)]; out_im.save(out)
render(['witch_hat','cowboy_hat','beanie','mouse_ears','top_hat'],'hat','/tmp/hats.png')
render(['bat_wings','demon_wings','butterfly_wings','katana','backpack'],'back','/tmp/backs.png')
