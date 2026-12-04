# Рендер превью моделей в Blender (Workbench, цвета вершин). Запуск: python3 render.py out_dir yaw name1 name2 ...
import bpy, struct, sys, math, os
from mathutils import Vector

def lin(u): return u / 12.92 if u <= 0.04045 else ((u + 0.055) / 1.055) ** 2.4

def load(path):
    d = open(path, "rb").read(); n = struct.unpack(">I", d[4:8])[0]; o = 8
    verts, faces, cols = [], [], []
    for _ in range(n):
        o += 1
        p = struct.unpack(">12h", d[o:o + 24]); o += 24
        c = d[o:o + 12]; o += 12
        b = len(verts)
        for k in range(4):
            x, y, z = p[k * 3] / 2048 * 16, p[k * 3 + 1] / 2048 * 16, p[k * 3 + 2] / 2048 * 16
            verts.append((x, -z, y))  # Minecraft (x, y вверх, z вперёд) → Blender (x, -y вперёд, z вверх)
            cols.append(tuple(lin(c[k * 3 + i] / 255) for i in range(3)) + (1,))
        faces.append((b, b + 1, b + 2, b + 3))
    return verts, faces, cols

def render(name, src, out, yaw, pitch=22):
    bpy.ops.wm.read_factory_settings(use_empty=True)
    sc = bpy.context.scene
    v, f, c = load(src)
    me = bpy.data.meshes.new(name); me.from_pydata(v, [], f); me.update()
    attr = me.color_attributes.new("Col", "FLOAT_COLOR", "CORNER")
    for poly in me.polygons:
        for li, vi in zip(poly.loop_indices, poly.vertices): attr.data[li].color = c[vi]
    ob = bpy.data.objects.new(name, me); sc.collection.objects.link(ob)
    xs = [p[0] for p in v]; ys = [p[1] for p in v]; zs = [p[2] for p in v]
    ctr = Vector(((min(xs) + max(xs)) / 2, (min(ys) + max(ys)) / 2, (min(zs) + max(zs)) / 2))
    size = max(max(xs) - min(xs), max(ys) - min(ys), max(zs) - min(zs))
    cam = bpy.data.cameras.new("c"); cam.type = "ORTHO"; cam.ortho_scale = size * 1.18
    co = bpy.data.objects.new("c", cam); sc.collection.objects.link(co); sc.camera = co
    yr, pr = math.radians(yaw), math.radians(pitch)
    d = Vector((math.sin(yr) * math.cos(pr), -math.cos(yr) * math.cos(pr), math.sin(pr))) * size * 4
    co.location = ctr + d
    co.rotation_euler = (ctr - co.location).to_track_quat("-Z", "Y").to_euler()
    sc.render.engine = "BLENDER_WORKBENCH"
    sh = sc.display.shading; sh.light = "FLAT"; sh.color_type = "VERTEX"
    sc.render.film_transparent = True
    sc.render.resolution_x = sc.render.resolution_y = 320
    sc.render.filepath = out
    sc.display.render_aa = "16"
    sc.view_settings.view_transform = "Standard"
    bpy.ops.render.render(write_still=True)

if __name__ == "__main__":
    a = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else sys.argv[1:]
    od, items = a[0], a[1:]
    for it in items:
        name, yaw = it.split(":")
        render(name, os.path.join(os.path.dirname(__file__), "models", name + ".mogb"), os.path.join(od, name + ".png"), float(yaw))
