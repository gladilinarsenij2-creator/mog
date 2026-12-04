# Детальная косметика: воксели по пол-пикселя Minecraft, скруглённые формы,
# мягкие тени в углах (AO), блики. Единицы — пиксели скина (1 = 1/16 блока).
import math, os, struct, random
STEP = float(os.environ.get("STEP", "0.34"))

OUT = os.path.join(os.path.dirname(__file__), "models")
os.makedirs(OUT, exist_ok=True)

def rgb(c): return ((c >> 16) & 255, (c >> 8) & 255, c & 255)
def hexc(r, g, b): return (max(0, min(255, int(r))) << 16) | (max(0, min(255, int(g))) << 8) | max(0, min(255, int(b)))
def mix(a, b, t):
    t = max(0.0, min(1.0, t)); A, B = rgb(a), rgb(b)
    return hexc(*(A[i] + (B[i] - A[i]) * t for i in range(3)))
def mul(c, k): r, g, b = rgb(c); return hexc(r * k, g * k, b * k)
def grad(stops, t):
    t = max(0.0, min(1.0, t)); n = len(stops) - 1; i = min(n - 1, int(t * n))
    return mix(stops[i], stops[i + 1], t * n - i)

# --- материалы: функции цвета от точки ---
def solid(c, noise=0.035):
    def f(x, y, z):
        r = random.Random(hash((round(x * 2), round(y * 2), round(z * 2), c)) & 0xffffffff).uniform(-noise, noise)
        return mul(c, 1 + r)
    return f
def gold(y0=0, y1=10):
    return lambda x, y, z: mul(grad([0xA8670E, 0xE0A21E, 0xFFD54A, 0xFFF1A6], (y - y0) / max(0.1, y1 - y0)), 1 + random.Random(hash((round(x*2), round(y*2), round(z*2)))).uniform(-.03, .03))
def metal(lo, hi, y0=0, y1=10): return lambda x, y, z: grad([lo, mix(lo, hi, .6), hi], (y - y0) / max(0.1, y1 - y0))
def gem(c, cx, cy, cz):
    hi = mix(c, 0xFFFFFF, .75); lo = mul(c, .55)
    def f(x, y, z):
        d = (x - cx) * -0.4 + (y - cy) * 0.7 + (z - cz) * 0.6
        return grad([lo, c, mix(c, 0xFFFFFF, .3), hi], 0.5 + d * 0.45)
    return f

class V:
    def __init__(s, step=STEP): s.s = step; s.v = {}
    def _rng(s, a, b):
        i0 = math.floor(min(a, b) / s.s); i1 = math.ceil(max(a, b) / s.s)
        return range(i0, i1 + 1)
    def fill(s, bb, pred, mat, part=0, over=True):
        (x0, y0, z0), (x1, y1, z1) = bb
        if not callable(mat): mat = solid(mat)
        for i in s._rng(x0, x1):
            x = (i + .5) * s.s
            for j in s._rng(y0, y1):
                y = (j + .5) * s.s
                for k in s._rng(z0, z1):
                    z = (k + .5) * s.s
                    if pred(x, y, z) and (over or (i, j, k) not in s.v):
                        s.v[(i, j, k)] = (mat(x, y, z), part)
        return s
    def carve(s, bb, pred):
        (x0, y0, z0), (x1, y1, z1) = bb
        for i in s._rng(x0, x1):
            for j in s._rng(y0, y1):
                for k in s._rng(z0, z1):
                    if pred((i + .5) * s.s, (j + .5) * s.s, (k + .5) * s.s): s.v.pop((i, j, k), None)
        return s
    def paint(s, pred, mat):
        if not callable(mat): mat = solid(mat)
        for (i, j, k), (c, p) in list(s.v.items()):
            x, y, z = (i + .5) * s.s, (j + .5) * s.s, (k + .5) * s.s
            if pred(x, y, z): s.v[(i, j, k)] = (mat(x, y, z), p)
        return s
    # ---- примитивы ----
    def box(s, a, b, mat, part=0, **kw): return s.fill((a, b), lambda x, y, z: True, mat, part, **kw)
    def rbox(s, a, b, r, mat, part=0, **kw):
        cx, cy, cz = [(a[i] + b[i]) / 2 for i in range(3)]; hx, hy, hz = [(b[i] - a[i]) / 2 - r for i in range(3)]
        def p(x, y, z):
            dx, dy, dz = max(abs(x - cx) - hx, 0), max(abs(y - cy) - hy, 0), max(abs(z - cz) - hz, 0)
            return dx * dx + dy * dy + dz * dz <= r * r
        return s.fill((a, b), p, mat, part, **kw)
    def ell(s, c, r, mat, part=0, cut=None, **kw):
        rx, ry, rz = r if isinstance(r, tuple) else (r, r, r)
        def p(x, y, z):
            return ((x - c[0]) / rx) ** 2 + ((y - c[1]) / ry) ** 2 + ((z - c[2]) / rz) ** 2 <= 1 and (cut is None or cut(x, y, z))
        return s.fill(((c[0] - rx, c[1] - ry, c[2] - rz), (c[0] + rx, c[1] + ry, c[2] + rz)), p, mat, part, **kw)
    def cyl(s, axis, c, r, h0, h1, mat, part=0, rin=0, **kw):
        ax = "xyz".index(axis); o = [i for i in range(3) if i != ax]
        lo = list(c); hi = list(c); lo[ax] = h0; hi[ax] = h1
        for i in o: lo[i] -= r; hi[i] += r
        def p(*q):
            d = (q[o[0]] - c[o[0]]) ** 2 + (q[o[1]] - c[o[1]]) ** 2
            return rin * rin <= d <= r * r and h0 <= q[ax] <= h1
        return s.fill((tuple(lo), tuple(hi)), p, mat, part, **kw)
    def torus(s, axis, c, R, r, mat, part=0, cut=None, **kw):
        ax = "xyz".index(axis); o = [i for i in range(3) if i != ax]
        lo = [c[i] - R - r for i in range(3)]; hi = [c[i] + R + r for i in range(3)]; lo[ax] = c[ax] - r; hi[ax] = c[ax] + r
        def p(*q):
            d = math.hypot(q[o[0]] - c[o[0]], q[o[1]] - c[o[1]]) - R
            return d * d + (q[ax] - c[ax]) ** 2 <= r * r and (cut is None or cut(*q))
        return s.fill((tuple(lo), tuple(hi)), p, mat, part, **kw)
    def capsule(s, a, b, r, mat, part=0, r2=None, **kw):
        r2 = r if r2 is None else r2
        lo = [min(a[i], b[i]) - max(r, r2) for i in range(3)]; hi = [max(a[i], b[i]) + max(r, r2) for i in range(3)]
        ab = [b[i] - a[i] for i in range(3)]; L = sum(v * v for v in ab) or 1e-9
        def p(*q):
            t = max(0, min(1, sum((q[i] - a[i]) * ab[i] for i in range(3)) / L))
            d = sum((q[i] - a[i] - ab[i] * t) ** 2 for i in range(3))
            rr = r + (r2 - r) * t
            return d <= rr * rr
        return s.fill((tuple(lo), tuple(hi)), p, mat, part, **kw)
    def cone(s, base, tip, r, mat, part=0, **kw): return s.capsule(base, tip, r, mat, part, r2=0.05, **kw)
    def slab(s, plane, depth, mask2d, bb2d, mat, part=0, **kw):
        """Плоская фигура: plane='xy' (толщина по z от depth[0] до depth[1]) или 'zy'/'xz'."""
        a, b = plane[0], plane[1]; ax = ({"x", "y", "z"} - {a, b}).pop()
        idx = {"x": 0, "y": 1, "z": 2}
        lo = [0, 0, 0]; hi = [0, 0, 0]
        lo[idx[a]], lo[idx[b]] = bb2d[0]; hi[idx[a]], hi[idx[b]] = bb2d[1]; lo[idx[ax]], hi[idx[ax]] = depth
        def p(*q):
            d = depth if not callable(depth[0]) else None
            return mask2d(q[idx[a]], q[idx[b]])
        return s.fill((tuple(lo), tuple(hi)), p, mat, part, **kw)
    def mirror_x(s, part_from=None, part_to=None):
        for (i, j, k), (c, p) in list(s.v.items()):
            if part_from is not None and p != part_from: continue
            s.v[(-i - 1, j, k)] = (c, part_to if part_to is not None else p)
        return s

    # ---- экспорт ----
    def save(s, name, dx=0, dy=0, dz=0):
        v = s.v; S = s.s
        occ = lambda q: q in v
        faces = [  # нормаль, 4 угла (смещения вершин), оттенок
            ((0, 1, 0), [(0, 1, 0), (0, 1, 1), (1, 1, 1), (1, 1, 0)], 1.00),
            ((0, -1, 0), [(0, 0, 0), (1, 0, 0), (1, 0, 1), (0, 0, 1)], 0.58),
            ((0, 0, 1), [(0, 0, 1), (1, 0, 1), (1, 1, 1), (0, 1, 1)], 0.88),
            ((0, 0, -1), [(0, 0, 0), (0, 1, 0), (1, 1, 0), (1, 0, 0)], 0.74),
            ((1, 0, 0), [(1, 0, 0), (1, 1, 0), (1, 1, 1), (1, 0, 1)], 0.82),
            ((-1, 0, 0), [(0, 0, 0), (0, 0, 1), (0, 1, 1), (0, 1, 0)], 0.80),
        ]
        AO = [0.50, 0.68, 0.85, 1.0]
        ys = [j for (_, j, _) in v] or [0]; ymin, ymax = min(ys), max(ys)
        out = bytearray(); n = 0
        for (i, j, k), (c, part) in v.items():
            for nrm, corners, sh in faces:
                q = (i + nrm[0], j + nrm[1], k + nrm[2])
                if q in v and v[q][1] == part: continue
                cols = []; pts = []
                for cx, cy, cz in corners:
                    # соседи вокруг вершины в слое снаружи грани
                    sx = [d for d in range(3) if nrm[d] == 0]
                    off = [cx * 2 - 1, cy * 2 - 1, cz * 2 - 1]
                    a = list(q); a[sx[0]] += off[sx[0]]
                    b = list(q); b[sx[1]] += off[sx[1]]
                    cc = list(q); cc[sx[0]] += off[sx[0]]; cc[sx[1]] += off[sx[1]]
                    s1, s2, s3 = occ(tuple(a)), occ(tuple(b)), occ(tuple(cc))
                    ao = 0 if (s1 and s2) else 3 - (s1 + s2 + s3)
                    hgt = 0.84 + 0.16 * ((j + cy - ymin) / max(1, ymax - ymin + 1))
                    cc2 = mul(c, sh * AO[ao] * hgt)
                    if nrm[1] == 1: cc2 = mix(cc2, 0xFFFFFF, 0.07)
                    cols.append(cc2)
                    pts.append(((i + cx) * S + dx, (j + cy) * S + dy, (k + cz) * S + dz))
                out += struct.pack(">B", part)
                for p in pts:
                    for t in p: out += struct.pack(">h", int(round(t / 16 * 2048)))
                for col in cols: out += bytes(rgb(col))
                n += 1
        open(f"{OUT}/{name}.mogb", "wb").write(struct.pack(">4sI", b"MOGB", n) + out)
        return n
