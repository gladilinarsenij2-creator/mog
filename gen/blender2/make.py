# MogLauncher 3D-косметика v2: гладкие модели, фаски, запечённое затенение (AO) по вершинам.
import bpy, bmesh, math, os
from mathutils import Vector
OUT = os.path.abspath("models"); os.makedirs(OUT, exist_ok=True)
LIGHT = Vector((0.35, -0.55, 0.8)).normalized()

def clear():
    bpy.ops.object.select_all(action='SELECT'); bpy.ops.object.delete()
    for c in (bpy.data.meshes, bpy.data.curves): 
        for x in list(c): c.remove(x)
def mat(name, rgb, emit=0.0):
    m = bpy.data.materials.new(name); m["rgb"] = rgb; m["emit"] = emit; return m
def setm(o, m): o.data.materials.clear(); o.data.materials.append(m); return o
def part(o, p): o["part"] = p; return o
def smooth(o, sub=1, bevel=0.0):
    bpy.context.view_layer.objects.active = o
    if bevel: b = o.modifiers.new("b", 'BEVEL'); b.width = bevel; b.segments = 2
    if sub: s = o.modifiers.new("s", 'SUBSURF'); s.levels = sub; s.render_levels = sub
    for md in list(o.modifiers): bpy.ops.object.modifier_apply(modifier=md.name)
    for p in o.data.polygons: p.use_smooth = True
    return o

def bake_ao():
    sc = bpy.context.scene; sc.render.engine = 'CYCLES'; sc.cycles.samples = 64; sc.cycles.device = 'CPU'
    objs = [o for o in sc.objects if o.type == 'MESH']
    for o in objs:
        if "AO" not in o.data.color_attributes: o.data.color_attributes.new("AO", 'FLOAT_COLOR', 'POINT')
        o.data.color_attributes.active_color = o.data.color_attributes["AO"]
    bpy.ops.object.select_all(action='DESELECT')
    for o in objs: o.select_set(True)
    bpy.context.view_layer.objects.active = objs[0]
    sc.render.bake.target = 'VERTEX_COLORS'
    sc.world = sc.world or bpy.data.worlds.new("w")
    try: bpy.ops.object.bake(type='AO')
    except Exception as e: print("bake fail", e)

def export(name):
    bake_ao()
    deps = bpy.context.evaluated_depsgraph_get(); lines = []
    for o in bpy.context.scene.objects:
        if o.type != 'MESH': continue
        prt = o.get("part", 0); me = o.data; mw = o.matrix_world; nm = mw.to_3x3()
        ao = me.color_attributes.get("AO")
        for poly in me.polygons:
            m = me.materials[poly.material_index] if me.materials else None
            rgb = list(m["rgb"]) if m else [255, 255, 255]; emit = m["emit"] if m else 0
            vids = list(poly.vertices)
            tris = [vids] if len(vids) in (3, 4) else [[vids[0], vids[i], vids[i + 1]] for i in range(1, len(vids) - 1)]
            for t in tris:
                if len(t) == 3: t = t + [t[2]]
                pts, cols = [], []
                for vi in t:
                    v = mw @ me.vertices[vi].co; n = (nm @ me.vertices[vi].normal).normalized()
                    a = ao.data[vi].color[0] if ao else 1.0
                    k = (0.42 + 0.58 * max(0.0, n.dot(LIGHT)) + 0.12 * max(0.0, n.z)) * (0.55 + 0.45 * a)
                    k = k * (1 - emit) + emit * 1.15
                    c = [min(255, int(x * k)) for x in rgb]
                    pts += [v.x, v.z, -v.y]; cols.append("FF%02X%02X%02X" % tuple(c))
                lines.append(f"{prt} " + " ".join(f"{p:.4f}" for p in pts) + " " + " ".join(cols))
    open(os.path.join(OUT, name + ".mogm"), "w").write("\n".join(lines) + "\n"); print(name, len(lines))

GOLD, GOLD2, RUBY, AMET, PEARL = mat("g", (255, 196, 40)), mat("g2", (214, 150, 18)), mat("r", (230, 30, 60)), mat("a", (170, 90, 255), 0.25), mat("p", (255, 250, 235))

# ---- Корона: обод с фаской, 5 зубцов-лепестков, камни-кабошоны
clear()
bpy.ops.mesh.primitive_cylinder_add(vertices=32, radius=0.30, depth=0.12, location=(0, 0, 0.56), end_fill_type='NOTHING')
o = bpy.context.object; sol = o.modifiers.new("t", 'SOLIDIFY'); sol.thickness = 0.03; smooth(setm(o, GOLD), 1, 0.008)
for i in range(5):
    a = i * math.tau / 5
    bpy.ops.mesh.primitive_cone_add(vertices=8, radius1=0.085, depth=0.2, location=(math.cos(a) * 0.3, math.sin(a) * 0.3, 0.71))
    smooth(setm(bpy.context.object, GOLD), 1)
    bpy.ops.mesh.primitive_uv_sphere_add(segments=12, ring_count=8, radius=0.032, location=(math.cos(a) * 0.3, math.sin(a) * 0.3, 0.775)); setm(bpy.context.object, PEARL)
    b = a + math.tau / 10
    bpy.ops.mesh.primitive_uv_sphere_add(segments=12, ring_count=8, radius=0.04, location=(math.cos(b) * 0.315, math.sin(b) * 0.315, 0.56))
    o = bpy.context.object; o.scale = (1, 1, 1.2); setm(o, RUBY if i % 2 else AMET)
export("crown3d")

# ---- Нимб: светящийся тор
clear()
bpy.ops.mesh.primitive_torus_add(major_segments=40, minor_segments=10, major_radius=0.27, minor_radius=0.03, location=(0, 0, 0.8))
smooth(setm(bpy.context.object, mat("h", (255, 236, 150), 0.7)), 0)
export("halo3d")

# ---- Рожки: изогнутые, гладкие, с тёмными кончиками
clear()
H1, H2 = mat("h1", (150, 25, 30)), mat("h2", (35, 8, 10))
for side in (-1, 1):
    bm = bmesh.new(); rings = []; N = 14
    for i in range(N + 1):
        t = i / N
        c = Vector((side * (0.15 + 0.13 * t), 0.03 - 0.1 * t * t, 0.46 + 0.26 * t - 0.05 * t * t))
        r = 0.06 * (1 - t) ** 0.9 + 0.004
        rings.append([bm.verts.new(c + Vector((math.cos(a) * r, math.sin(a) * r, 0))) for a in [k * math.tau / 12 for k in range(12)]])
    for A, B in zip(rings, rings[1:]):
        for k in range(12): bm.faces.new([A[k], A[(k + 1) % 12], B[(k + 1) % 12], B[k]])
    me = bpy.data.meshes.new("horn"); bm.to_mesh(me); o = bpy.data.objects.new("horn", me); bpy.context.scene.collection.objects.link(o)
    o.data.materials.append(H1); o.data.materials.append(H2)
    for p in o.data.polygons: p.material_index = 1 if p.center.z > 0.62 else 0; p.use_smooth = True
export("horns")

# ---- Кошачьи ушки: мягкие с розовой серединкой
clear()
FUR, PINK = mat("f", (60, 52, 66)), mat("pk", (250, 140, 190))
for side in (-1, 1):
    bpy.ops.mesh.primitive_cone_add(vertices=3, radius1=0.13, depth=0.22, location=(side * 0.17, 0.0, 0.6), rotation=(0, side * -0.3, math.pi / 2))
    o = bpy.context.object; o.scale = (1, 0.45, 1); bpy.ops.object.transform_apply(scale=True); smooth(setm(o, FUR), 0, 0.012)
    bpy.ops.mesh.primitive_cone_add(vertices=3, radius1=0.08, depth=0.15, location=(side * 0.17, -0.03, 0.585), rotation=(0, side * -0.3, math.pi / 2))
    o = bpy.context.object; o.scale = (1, 0.3, 1); bpy.ops.object.transform_apply(scale=True); smooth(setm(o, PINK), 0, 0.006)
export("cat_ears")

# ---- China Hat
clear()
bpy.ops.mesh.primitive_cone_add(vertices=40, radius1=0.55, radius2=0.0, depth=0.22, location=(0, 0, 0.62))
o = bpy.context.object; o.modifiers.new("t", 'SOLIDIFY').thickness = 0.015; smooth(setm(o, mat("cr", (220, 40, 40))), 0)
bpy.ops.mesh.primitive_torus_add(major_segments=40, minor_segments=6, major_radius=0.54, minor_radius=0.016, location=(0, 0, 0.515)); smooth(setm(bpy.context.object, GOLD), 0)
bpy.ops.mesh.primitive_uv_sphere_add(segments=12, ring_count=8, radius=0.04, location=(0, 0, 0.74)); setm(bpy.context.object, GOLD)
export("china_hat")

# ---- Крылья: многослойные перья (ангел) и перепонки с костями (дракон)
def feather(p, base, ang, ln, w, m, z):
    bpy.ops.mesh.primitive_uv_sphere_add(segments=10, ring_count=6, radius=1, location=base)
    o = bpy.context.object; o.scale = (ln / 2, 0.012, w / 2); o.rotation_euler = (0, -ang, 0)
    o.location = base + Vector((math.cos(ang) * ln / 2, z, math.sin(ang) * ln / 2))
    bpy.ops.object.transform_apply(location=True, rotation=True, scale=True)
    for pl in o.data.polygons: pl.use_smooth = True
    return part(setm(o, m), p)

clear()
W1, W2, W3 = mat("w1", (250, 250, 255)), mat("w2", (225, 230, 245)), mat("w3", (200, 208, 230))
for side, p in ((1, 1), (-1, 2)):
    # три ряда перьев: маховые (длинные), средние, кроющие
    for i in range(7):
        t = i / 6; ang = math.radians(35 - t * 70)
        b = Vector((side * 0.06, 0, 0.12 - t * 0.05))
        a2 = ang if side == 1 else math.pi - ang
        feather(p, b, a2, 0.55 + 0.3 * (1 - abs(t - 0.3)), 0.11, W3, 0.0)
    for i in range(6):
        t = i / 5; ang = math.radians(30 - t * 60); a2 = ang if side == 1 else math.pi - ang
        feather(p, Vector((side * 0.05, 0, 0.12 - t * 0.04)), a2, 0.4 + 0.15 * (1 - t), 0.1, W2, -0.012)
    for i in range(5):
        t = i / 4; ang = math.radians(25 - t * 45); a2 = ang if side == 1 else math.pi - ang
        feather(p, Vector((side * 0.04, 0, 0.12 - t * 0.03)), a2, 0.24, 0.09, W1, -0.024)
export("angel_wings")

clear()
MEM, BONE = mat("m", (110, 40, 190)), mat("bn", (40, 16, 60))
for side, p in ((1, 1), (-1, 2)):
    tips = [Vector((side * x, 0, z)) for x, z in [(1.0, 0.45), (0.95, 0.05), (0.75, -0.25), (0.45, -0.38)]]
    root, elbow = Vector((side * 0.05, 0, 0.1)), Vector((side * 0.45, 0, 0.55))
    # перепонка: веер треугольников между пальцами, чуть провисает
    bm = bmesh.new()
    pts = [elbow] + tips + [root]
    vs = [bm.verts.new(v) for v in pts]
    for i in range(1, len(vs) - 1): bm.faces.new([vs[0], vs[i], vs[i + 1]] if side == 1 else [vs[0], vs[i + 1], vs[i]])
    me = bpy.data.meshes.new("mem"); bm.to_mesh(me); o = bpy.data.objects.new("mem", me); bpy.context.scene.collection.objects.link(o)
    o.modifiers.new("t", 'SOLIDIFY').thickness = 0.012; smooth(part(setm(o, MEM), p), 2)
    for a, b in [(root, elbow)] + [(elbow, t) for t in tips]:
        d = b - a; bpy.ops.mesh.primitive_cylinder_add(vertices=8, radius=0.022, depth=d.length, location=(a + b) / 2)
        c = bpy.context.object; c.rotation_mode = 'QUATERNION'; c.rotation_quaternion = d.to_track_quat('Z', 'Y')
        bpy.ops.object.transform_apply(location=True, rotation=True, scale=True); smooth(part(setm(c, BONE), p), 1)
    bpy.ops.mesh.primitive_cone_add(vertices=8, radius1=0.035, depth=0.12, location=elbow + Vector((side * 0.02, 0, 0.06))); smooth(part(setm(bpy.context.object, BONE), p), 0)
export("dragon_wings")
