# 3D-косметика MogLauncher в Blender. Экспорт: полигоны с запечённым светом → формат для мода.
import bpy, bmesh, math, os
from mathutils import Vector, Matrix

OUT = os.path.abspath("models"); os.makedirs(OUT, exist_ok=True)
LIGHT = Vector((0.35, -0.5, 0.8)).normalized()

def clear():
    bpy.ops.object.select_all(action='SELECT'); bpy.ops.object.delete()
    for m in list(bpy.data.meshes): bpy.data.meshes.remove(m)

def mat(name, rgb):
    m = bpy.data.materials.get(name) or bpy.data.materials.new(name)
    m.diffuse_color = (rgb[0] / 255, rgb[1] / 255, rgb[2] / 255, 1); return m

def setmat(obj, m): obj.data.materials.clear(); obj.data.materials.append(m)
def tag(obj, part): obj["part"] = part; return obj

def apply_all(obj):
    bpy.context.view_layer.objects.active = obj
    for md in list(obj.modifiers): bpy.ops.object.modifier_apply(modifier=md.name)

def export(name):
    """Каждая грань → квадрат (треугольник с повтором вершины). Свет запекаем в цвет. Оси Blender → Minecraft."""
    lines = []
    deps = bpy.context.evaluated_depsgraph_get()
    for obj in bpy.context.scene.objects:
        if obj.type != 'MESH': continue
        part = obj.get("part", 0)
        ev = obj.evaluated_get(deps); me = ev.to_mesh()
        mw = obj.matrix_world
        for poly in me.polygons:
            col = me.materials[poly.material_index].diffuse_color if me.materials else (1, 1, 1, 1)
            n = (mw.to_3x3() @ poly.normal).normalized()
            k = 0.5 + 0.5 * max(0.0, n.dot(LIGHT)) + 0.08 * max(0.0, n.z)
            r, g, b = [min(255, int(c * 255 * k)) for c in col[:3]]
            vs = [mw @ me.vertices[i].co for i in poly.vertices]
            tris = [vs] if len(vs) in (3, 4) else [[vs[0], vs[i], vs[i + 1]] for i in range(1, len(vs) - 1)]
            for t in tris:
                if len(t) == 3: t = t + [t[2]]
                pts = []
                for v in t: pts += [v.x, v.z, -v.y]  # Blender (x, y, z-вверх) → Minecraft (x, y-вверх, z-вперёд)
                lines.append(f"{part} " + " ".join(f"{p:.4f}" for p in pts) + f" FF{r:02X}{g:02X}{b:02X}")
        ev.to_mesh_clear()
    with open(os.path.join(OUT, name + ".mogm"), "w") as f: f.write("\n".join(lines) + "\n")
    print(name, len(lines), "граней")

GOLD, GOLD_D, GEM, GEM2 = mat("gold", (250, 204, 21)), mat("goldd", (202, 138, 4)), mat("gem", (168, 85, 247)), mat("gem2", (239, 68, 68))

def link(o, m, part=0):
    setmat(o, m); tag(o, part); return o
def cyl(r, d, loc, rot=(0,0,0), v=24, r2=None):
    if r2 is None: bpy.ops.mesh.primitive_cylinder_add(vertices=v, radius=r, depth=d, location=loc, rotation=rot)
    else: bpy.ops.mesh.primitive_cone_add(vertices=v, radius1=r, radius2=r2, depth=d, location=loc, rotation=rot)
    return bpy.context.object
def box(sx, sy, sz, loc, rot=(0,0,0)):
    bpy.ops.mesh.primitive_cube_add(size=1, location=loc, rotation=rot); o = bpy.context.object; o.scale = (sx, sy, sz); return o
def sph(r, loc, seg=16, ring=10, scale=(1,1,1)):
    bpy.ops.mesh.primitive_uv_sphere_add(segments=seg, ring_count=ring, radius=r, location=loc); o = bpy.context.object; o.scale = scale; return o

# ===== ШАПКИ (голова: низ 0, макушка 0.5, ширина ±0.25, перёд — минус y) =====
# Шляпа ведьмы
clear()
HAT, BAND, BUCK = mat("wh", (44, 30, 58)), mat("whb", (139, 92, 246)), mat("whg", (250, 204, 21))
link(cyl(0.46, 0.025, (0, 0, 0.5)), HAT)
link(cyl(0.29, 0.07, (0, 0, 0.545)), BAND)
z, r, off = 0.58, 0.27, 0.0
for i in range(7):
    t = i / 7; h = 0.075; r2 = 0.27 * (1 - (i + 1) / 7) + 0.01
    o = cyl(r, h, (0, off, z + h / 2), r2=r2, v=20)
    link(o, HAT); z += h * 0.92; r = r2; off += 0.012 + 0.03 * t * t
link(box(0.09, 0.02, 0.07, (0, -0.29, 0.545)), BUCK)
export("witch_hat")

# Ковбойская шляпа
clear()
LEA, LEAD = mat("cb", (146, 94, 52)), mat("cbd", (92, 56, 30))
b = cyl(0.5, 0.03, (0, 0, 0.5), v=32); b.scale = (1.0, 0.85, 1); link(b, LEA)
for s in (-1, 1):
    e = cyl(0.12, 0.03, (s * 0.44, 0, 0.55), rot=(0, s * 0.9, 0), v=16); e.scale = (1, 2.6, 1); link(e, LEA)
c = cyl(0.27, 0.2, (0, 0, 0.61), v=28, r2=0.24); c.scale = (1, 0.9, 1); link(c, LEA)
link(cyl(0.275, 0.05, (0, 0, 0.535), v=28), LEAD).scale = (1, 0.9, 1)
d = box(0.04, 0.3, 0.06, (0, 0, 0.71)); link(d, LEAD)
export("cowboy_hat")

# Шапка-бини с помпоном
clear()
KN, KN2, POM = mat("bn", (236, 72, 153)), mat("bn2", (190, 40, 120)), mat("bnp", (253, 242, 248))
dm = sph(0.29, (0, 0, 0.47), seg=24, ring=12, scale=(1, 1, 0.75))
bm = bmesh.new(); bm.from_mesh(dm.data)
bmesh.ops.delete(bm, geom=[v for v in bm.verts if v.co.z < -0.05], context='VERTS'); bm.to_mesh(dm.data); bm.free()
link(dm, KN)
bpy.ops.mesh.primitive_torus_add(major_segments=28, minor_segments=8, major_radius=0.27, minor_radius=0.045, location=(0, 0, 0.47)); link(bpy.context.object, KN2)
link(sph(0.08, (0, 0, 0.7), seg=12, ring=8), POM)
export("beanie")

# Мышиные ушки
clear()
GR, PK = mat("ms", (148, 148, 160)), mat("msp", (244, 164, 196))
for s in (-1, 1):
    link(cyl(0.15, 0.04, (s * 0.2, 0, 0.66), rot=(math.pi / 2, 0, s * 0.25), v=24), GR)
    link(cyl(0.1, 0.02, (s * 0.2, -0.025, 0.66), rot=(math.pi / 2, 0, s * 0.25), v=24), PK)
link(box(0.5, 0.06, 0.04, (0, 0, 0.52)), GR)
export("mouse_ears")

# Цилиндр
clear()
BK, RD = mat("th", (24, 24, 28)), mat("thr", (190, 30, 60))
link(cyl(0.4, 0.025, (0, 0, 0.5), v=32), BK)
link(cyl(0.25, 0.36, (0, 0, 0.69), v=28), BK)
link(cyl(0.255, 0.06, (0, 0, 0.55), v=28), RD)
export("top_hat")

def wing(name, outline, col, rib_col, feathers):
    clear()
    for side, part in ((1, 1), (-1, 2)):
        bm = bmesh.new()
        vs = [bm.verts.new((side * x, 0.0, z)) for x, z in outline]
        f = bm.faces.new(vs if side == 1 else list(reversed(vs)))
        me = bpy.data.meshes.new(name); bm.to_mesh(me)
        obj = bpy.data.objects.new(name, me); bpy.context.scene.collection.objects.link(obj); setmat(obj, col); tag(obj, part)
        s = obj.modifiers.new("s", 'SOLIDIFY'); s.thickness = 0.025; apply_all(obj)
        for i, (x0, z0, x1, z1, w) in enumerate(feathers):
            mid = Vector((side * (x0 + x1) / 2, -0.02, (z0 + z1) / 2)); ln = math.hypot(x1 - x0, z1 - z0); ang = math.atan2(z1 - z0, side * (x1 - x0))
            bpy.ops.mesh.primitive_cube_add(size=1, location=mid, rotation=(0, -ang, 0))
            o = bpy.context.object; o.scale = (ln, 0.02, w); setmat(o, rib_col); tag(o, part)
    export(name)


# ===== СПИНА (точка 0 — между лопаток; крылья: часть 1 — левое, 2 — правое) =====
wing("bat_wings",
     [(0.05, 0.1), (0.35, 0.42), (0.75, 0.52), (1.0, 0.3), (0.88, 0.12), (0.8, -0.12), (0.62, -0.02), (0.52, -0.25), (0.36, -0.1), (0.24, -0.3), (0.12, -0.08)],
     mat("batm", (28, 24, 34)), mat("batb", (8, 6, 10)),
     [(0.05, 0.1, 0.75, 0.52, 0.035), (0.35, 0.42, 0.8, -0.12, 0.025), (0.35, 0.42, 0.52, -0.25, 0.025), (0.35, 0.42, 0.24, -0.3, 0.025)])
wing("demon_wings",
     [(0.05, 0.05), (0.3, 0.5), (0.55, 0.38), (0.8, 0.7), (0.92, 0.35), (1.1, 0.4), (0.95, 0.05), (1.05, -0.15), (0.75, -0.08), (0.7, -0.38), (0.45, -0.18), (0.3, -0.45), (0.15, -0.15)],
     mat("demm", (220, 38, 38)), mat("demb", (90, 10, 20)),
     [(0.05, 0.05, 0.8, 0.7, 0.04), (0.3, 0.5, 1.1, 0.4, 0.03), (0.3, 0.5, 1.05, -0.15, 0.03), (0.3, 0.5, 0.7, -0.38, 0.03), (0.3, 0.5, 0.3, -0.45, 0.03)])
# бабочка: два крыла-лепестка на сторону
def butterfly():
    clear()
    A, B, C = mat("bfa", (34, 211, 238)), mat("bfb", (139, 92, 246)), mat("bfc", (15, 23, 42))
    for side, part in ((1, 1), (-1, 2)):
        for (cx, cz, rx, rz, m) in ((0.42, 0.25, 0.42, 0.34, A), (0.34, -0.22, 0.3, 0.24, B)):
            bm = bmesh.new(); vs = []
            for k in range(28):
                a = k / 28 * math.tau
                vs.append(bm.verts.new((side * (cx + math.cos(a) * rx), 0.0, cz + math.sin(a) * rz)))
            bm.faces.new(vs if side == 1 else list(reversed(vs)))
            me = bpy.data.meshes.new("bf"); bm.to_mesh(me); o = bpy.data.objects.new("bf", me); bpy.context.scene.collection.objects.link(o); setmat(o, m); tag(o, part)
            s = o.modifiers.new("s", 'SOLIDIFY'); s.thickness = 0.02; apply_all(o)
            sp = sph(rx * 0.28, (side * (cx + rx * 0.35), -0.02, cz + rz * 0.2), seg=12, ring=6, scale=(1, 0.15, 1)); link(sp, C, part)
    export("butterfly_wings")
butterfly()

# Катана за спиной (часть 0, наискосок)
clear()
STEEL, GUARD, WRAP = mat("ks", (226, 232, 240)), mat("kg", (250, 204, 21)), mat("kw", (88, 28, 135))
rot = (0, math.radians(40), 0)
def along(t):  # точка вдоль катаны
    a = math.radians(40); return (math.sin(a) * t, 0.13, math.cos(a) * t)
link(box(0.05, 0.012, 0.95, along(0.2), rot), STEEL)
link(box(0.03, 0.03, 0.06, along(0.68), rot), STEEL)
link(cyl(0.06, 0.02, along(-0.3), rot=(math.pi / 2, 0, 0), v=16), GUARD)
link(box(0.045, 0.045, 0.3, along(-0.47), rot), WRAP)
link(box(0.05, 0.05, 0.03, along(-0.63), rot), GUARD)
export("katana")

# Рюкзак
clear()
BG, BG2, ZP = mat("bp", (79, 70, 229)), mat("bp2", (55, 48, 163)), mat("bpz", (226, 232, 240))
link(box(0.44, 0.22, 0.56, (0, 0.17, -0.02)), BG)
link(box(0.34, 0.08, 0.24, (0, 0.31, -0.12)), BG2)
link(box(0.3, 0.012, 0.02, (0, 0.352, -0.02)), ZP)
for s in (-1, 1): link(box(0.06, 0.04, 0.5, (s * 0.15, 0.04, 0.0)), BG2)
t = cyl(0.12, 0.44, (0, 0.17, 0.3), rot=(0, math.pi / 2, 0), v=16); t.scale = (1, 1, 1); link(t, BG)
export("backpack")
print("готово")
