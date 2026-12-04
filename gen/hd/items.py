from hdlib import *
import math, json, sys
CAT = {"hat": [], "back": [], "neck": [], "pet": []}
ONLY = set(sys.argv[1:])
def item(kind, name, title, **kw):
    def deco(fn):
        CAT[kind].append((name, title))
        if ONLY and name not in ONLY: return fn
        m = V(); fn(m); n = m.save(name, **kw); print(name, n)
        return fn
    return deco

# ---------- общие детали ----------
def FL(x, y):
    if x * x + y * y <= 1.0: return True
    if 0 <= y <= 2.7:
        w = 1.0 * (1 - y / 2.7) ** 0.85
        return abs(x - 0.45 * math.sin(y * 1.15)) <= w
    return False
def flame_mask(cx, cy, sc=1.0): return lambda a, b: FL((a - cx) / sc, (b - cy) / sc)
def flame_core(cx, cy, sc=1.0): return lambda a, b: FL((a - cx) / (sc * .55), (b - cy + .35 * sc) / (sc * .55))
def star_mask(cx, cy, R, r=None):
    r = r or R * .45
    def f(a, b):
        ang = math.atan2(b - cy, a - cx) - math.pi / 2; d = math.hypot(a - cx, b - cy)
        k = (ang % (2 * math.pi / 5)) / (2 * math.pi / 5)
        return d <= r + (R - r) * abs(1 - 2 * k) ** 1.6
    return f
def crown_mask(cx, cy, w):
    def f(a, b):
        x, y = (a - cx) / w, (b - cy) / w
        if -1 <= x <= 1 and -0.65 <= y <= -0.1: return True
        for px in (-1, 0, 1):
            if -0.1 <= y <= 0.8 - abs(x - px) * 1.9 and abs(x - px) < 0.42: return True
        return any((x - px) ** 2 + (y - 0.92) ** 2 < 0.04 for px in (-1, 0, 1))
    return f

# ================= КЕПКИ =================
def cap(m, main, dark, under, back=False, emblem=None):
    m.ell((0, 6.3, -.5), (4.85, 3.15, 5.0), main, cut=lambda x, y, z: y >= 6.3)
    if False: m.paint(lambda x, y, z: y > 7.2 and (abs(x) < .22 or abs(x - (z + .5) * .7) < .2 or abs(x + (z + .5) * .7) < .2), lambda x, y, z: mul(main, .8) if main > 0x404040 else mix(main, 0x55555F, .5))
    m.ell((0, 9.4, -.5), (.7, .45, .7), dark)
    m.cyl("y", (0, 0, -.5), 4.95, 6.1, 6.8, dark, rin=4.3)
    sgn = -1 if back else 1
    def yc(x, zz): return 6.55 - 0.04 * x * x - 0.035 * (zz - 3.4) ** 1.5
    def visor(x, y, z):
        zz = z * sgn
        if zz < 3.4: return False
        return (x / 4.9) ** 2 + ((zz - 3.4) / 5.6) ** 2 <= 1 and yc(x, zz) - .4 <= y <= yc(x, zz) + .35
    m.fill(((-5, 4.5, -9.5), (5, 7.5, 9.5)), visor, lambda x, y, z: under if y < yc(x, z * sgn) - .05 else main)
    m.paint(lambda x, y, z: visor(x, y, z) and ((x / 4.9) ** 2 + ((z * sgn - 3.4) / 5.6) ** 2) > .8 and y >= yc(x, z * sgn) - .05, lambda x, y, z: mul(main, .78) if main > 0x404040 else mix(main, 0x60606A, .45))
    if back:
        m.carve(((-1.6, 6, 2.5), (1.6, 7.9, 6)), lambda x, y, z: abs(x) < 1.5 and y < 7.7 and z > 2.5)
        m.box((-1.7, 7.7, 3.2), (1.7, 8.05, 5.0), dark)
    else:
        m.carve(((-1.6, 6, -6), (1.6, 7.9, -2.5)), lambda x, y, z: abs(x) < 1.5 and y < 7.7 and z < -2.5)
        m.box((-1.7, 7.7, -5.6), (1.7, 8.05, -3.4), dark)
    if emblem:
        mk, core, c1, c2 = emblem
        m.paint(lambda x, y, z: z * sgn > 1.0 and y > 6.85 and mk(x, y), c1)
        if core: m.paint(lambda x, y, z: z * sgn > 1.0 and y > 6.85 and core(x, y), c2)
BLK, WHT, RED = 0x2A2A31, 0xF2F2F4, 0xD7262B
@item("hat", "cap_black", "Чёрная кепка")
def _(m): cap(m, BLK, 0x121215, 0x2A2A30)
@item("hat", "cap_white", "Белая кепка")
def _(m): cap(m, WHT, 0xC9C9D0, 0x3A3A40)
@item("hat", "cap_grey", "Серая кепка")
def _(m): cap(m, 0x8A8A94, 0x5A5A63, 0x2A2A30)
@item("hat", "cap_red", "Красная кепка")
def _(m): cap(m, RED, 0x8F1418, 0x2A2A30)
@item("hat", "cap_black_back", "Чёрная назад")
def _(m): cap(m, BLK, 0x121215, 0x2A2A30, back=True)
@item("hat", "cap_white_back", "Белая назад")
def _(m): cap(m, WHT, 0xC9C9D0, 0x3A3A40, back=True)
@item("hat", "cap_purple", "Фиолетовая кепка")
def _(m): cap(m, 0x6D28D9, 0x3B0764, 0x1E1B2E)

# ================= КОРОНЫ =================
def ring_plate(m, R, th, y0, a0, shape, mat, h):
    """Пластина на кольце: shape(u, v) — u по дуге (px), v — высота от y0."""
    def p(x, y, z):
        r = math.hypot(x, z)
        if not (R - th <= r <= R): return False
        da = (math.atan2(x, z) - a0 + math.pi) % (2 * math.pi) - math.pi
        return shape(da * R, y - y0)
    m.fill(((-R, y0, -R), (R, y0 + h, R)), p, mat)
def crown(m, band, gemc, points="fleur", velvet=None, cross=None, gem2=None, spikes=None, R=5.0):
    y0, y1 = 7.0, 9.5
    m.cyl("y", (0, 0, 0), R, y0, y1, band, rin=R - .75)
    bright = lambda x, y, z: mix(band(x, y, z), 0xFFF6C8, .25) if callable(band) else band
    m.torus("y", (0, y0 + .2, 0), R + .1, .38, bright)
    m.torus("y", (0, y1 - .05, 0), R + .1, .34, bright)
    N = 8
    for i in range(N):
        a = i / N * 2 * math.pi; ox, oz = math.sin(a), math.cos(a)
        g = gemc if (i % 2 == 0 or not gem2) else gem2
        big = i % 2 == 0
        m.ell((ox * (R + .05), (y0 + y1) / 2, oz * (R + .05)), (.8 if big else .6,) * 3, gem(g, ox * R, 8.3, oz * R))
        if points == "fleur":
            h = 3.3 if big else 2.3; w = 1.95 if big else 1.45
            ring_plate(m, R, .7, y1, a, lambda u, v, h=h, w=w: 0 <= v <= h and abs(u) <= w * (1 - v / h) ** 1.15, band, h)
            if big:
                tx, tz = ox * (R - .35), oz * (R - .35)
                m.ell((tx, y1 + h - .1, tz), .5, band)
                ring_plate(m, R, .6, y1 + h, a, lambda u, v: (abs(u) <= .28 and v <= 1.6) or (abs(u) <= .85 and 0.75 <= v <= 1.15), band, 1.7)
            else:
                m.ell((ox * (R - .35), y1 + h + .25, oz * (R - .35)), .55, lambda x, y, z: 0xFFF7E0)
        elif points == "spike":
            h = 4.4 if big else 2.8; w = 1.35 if big else 1.0
            ring_plate(m, R, .75, y1, a, lambda u, v, h=h, w=w: 0 <= v <= h and abs(u) <= w * (1 - v / h), spikes or band, h)
            if big: m.ell((ox * (R - .2), y1 + 1.2, oz * (R - .2)), (.55, .85, .55), gem(gem2 or g, ox * R, y1 + 1.2, oz * R))
    if velvet:
        m.ell((0, y1 - .6, 0), (R - .65, 3.3, R - .65), velvet, cut=lambda x, y, z: y >= y1 - .6, over=False)
        for ax in ("x", "z"):
            m.torus(ax, (0, y1 - .6, 0), R - .55, .34, band, cut=lambda x, y, z: y >= y1 - .3)
        if cross:
            m.ell((0, y1 + 3.05, 0), .85, band)
            m.box((-.32, y1 + 3.6, -.32), (.32, y1 + 5.9, .32), band); m.box((-1.05, y1 + 4.6, -.32), (1.05, y1 + 5.2, .32), band)
def gold2(y0, y1): return lambda x, y, z: mul(grad([0xA0600C, 0xDB9D1C, 0xFAC935, 0xFFE98A], (y - y0) / (y1 - y0)), 1 + random.Random(hash((round(x*3), round(y*3), round(z*3)))).uniform(-.03, .03))
G = gold2(7, 14); SIL = metal(0x8E8E99, 0xF4F4F8, 7, 13); DARK = metal(0x141418, 0x4A4A55, 7, 14)
@item("hat", "crown_ruby", "Корона с рубинами")
def _(m): crown(m, G, 0xE11D48)
@item("hat", "crown_sapphire", "Корона с сапфирами")
def _(m): crown(m, G, 0x2563EB)
@item("hat", "crown_amethyst", "Корона с аметистами")
def _(m): crown(m, G, 0x9333EA, gem2=0x2563EB)
@item("hat", "crown_royal", "Королевская корона")
def _(m): crown(m, G, 0xE11D48, velvet=solid(0xB4111B), cross=True)
@item("hat", "crown_royal_violet", "Фиолетовая королевская")
def _(m): crown(m, G, 0x2563EB, velvet=solid(0x3B1C8C), cross=True)
@item("hat", "crown_dark", "Тёмная корона")
def _(m): crown(m, DARK, 0xA855F7, points="spike", gem2=0xC084FC)
@item("hat", "crown_dark2", "Корона ночи")
def _(m): crown(m, DARK, 0x7C3AED, points="fleur")
@item("hat", "crown_silver", "Серебряная корона")
def _(m): crown(m, SIL, 0x9333EA, points="spike", gem2=0xA855F7)

def shards(m, base, cols, flame=False):
    m.cyl("y", (0, 0, 0), 5.0, 7.2, 9.0, base, rin=4.2)
    m.torus("y", (0, 7.4, 0), 5.05, .4, base)
    random.seed(7 if flame else 3)
    for i in range(22):
        a = i / 22 * 2 * math.pi + random.uniform(-.08, .08)
        h = random.choice([2.2, 3.0, 4.2, 5.4]) if i % 2 == 0 else random.choice([1.6, 2.4])
        cx, cz = math.sin(a) * 4.7, math.cos(a) * 4.7
        tip = (cx * (1.08 if not flame else 1.0) + (random.uniform(-.6, .6) if flame else 0), 8.6 + h, cz * 1.08 + (random.uniform(-.6, .6) if flame else 0))
        m.cone((cx, 8.4, cz), tip, .95 if i % 2 == 0 else .75, lambda x, y, z, h=h: grad(cols, (y - 8.4) / (h + .3)))
@item("hat", "crown_ice", "Ледяная корона")
def _(m): shards(m, metal(0x1E6FB8, 0x7DD3FC, 7, 9), [0x1D8FE0, 0x5CC6FA, 0xB8ECFF, 0xF3FCFF])
@item("hat", "crown_fire", "Огненная корона")
def _(m): shards(m, gold(7, 9.5), [0xC2410C, 0xF97316, 0xFBBF24, 0xFEF3C7], flame=True)

# ================= НАУШНИКИ / УШКИ =================
def phones(m, band, cup, acc, glow=False, mic=False, emb=None):
    m.torus("z", (0, 5.0, 0), 5.5, .75, band, cut=lambda x, y, z: y >= 5.2)
    m.torus("z", (0, 5.0, 0), 4.85, .45, lambda x, y, z: mul(band(x, y, z) if callable(band) else band, .65), cut=lambda x, y, z: y >= 6.5)
    for sx in (-1, 1):
        m.capsule((sx * 5.5, 5.0, 0), (sx * 5.5, 6.6, 0), .6, cup)
        m.cyl("x", (0, 3.6, 0), 2.7, *sorted((sx * 4.3, sx * 6.5)), cup)
        m.cyl("x", (0, 3.6, 0), 2.75, *sorted((sx * 4.2, sx * 4.9)), 0x18181B)          # подушка
        m.cyl("x", (0, 3.6, 0), 2.0, *sorted((sx * 6.4, sx * 6.9)), lambda x, y, z: mul(cup(x, y, z) if callable(cup) else cup, .8))
        if glow:
            m.cyl("x", (0, 3.6, 0), 2.05, *sorted((sx * 6.45, sx * 7.0)), lambda x, y, z: acc, rin=1.45)
            m.cyl("x", (0, 3.6, 0), .9, *sorted((sx * 6.6, sx * 7.0)), lambda x, y, z: mix(acc, 0xFFFFFF, .4))
        if emb:
            m.slab("zy", (sx * 6.6, sx * 7.1) if sx > 0 else (sx * 7.1, sx * 6.6), emb, ((-2, 1.6), (2, 5.6)), lambda x, y, z: acc)
    if mic:
        pts = [(-5.6, 2.6, 1.5), (-5.2, 1.8, 3.2), (-4.0, 1.4, 4.6), (-2.6, 1.4, 5.0)]
        for a, b in zip(pts, pts[1:]): m.capsule(a, b, .32, 0x27272A)
        m.ell((-2.3, 1.4, 5.0), .6, acc)
P_BLK = solid(0x1F1F24)
@item("hat", "hp_neon", "Наушники неон")
def _(m): phones(m, solid(0x18181B), solid(0x232329), 0x22D3EE, glow=True)
@item("hat", "hp_white", "Белые наушники")
def _(m): phones(m, solid(0xE8E8EC), solid(0xF4F4F6), 0xB8C4D6, glow=True)
@item("hat", "hp_purple", "Фиолетовые наушники")
def _(m): phones(m, solid(0x1A1528), solid(0x241B3A), 0xA855F7, glow=True)
@item("hat", "hp_star", "Наушники со звездой")
def _(m): phones(m, solid(0x18181B), solid(0x26262C), 0xFACC15, emb=star_mask(0, 3.6, 2.0))
@item("hat", "hp_star_white", "Белые со звездой")
def _(m): phones(m, solid(0xE8E8EC), solid(0xF4F4F6), 0x3B82F6, emb=star_mask(0, 3.6, 2.0))
@item("hat", "hp_gamer_red", "Игровые красные")
def _(m): phones(m, solid(0x141416), solid(0x1F1F23), 0xEF4444, glow=True, mic=True)
@item("hat", "hp_gamer_white", "Игровые белые")
def _(m): phones(m, solid(0xEDEDF0), solid(0xF7F7F8), 0xDC2626, glow=True, mic=True)
def ears(m, col, inner):
    m.torus("z", (0, 5.0, 0), 5.0, .5, col, cut=lambda x, y, z: y >= 4.0)
    for sx in (-1, 1):
        cx = sx * 2.8
        tri = lambda a, b, cx=cx: 0 <= b - 8.3 <= 4.2 and abs(a - cx - sx * (b - 8.3) * .12) <= 2.0 * (1 - (b - 8.3) / 4.2)
        m.slab("xy", (-.7, .7), tri, ((cx - 2.6, 8.3), (cx + 2.6, 12.6)), col)
        inn = lambda a, b, cx=cx: 0.6 <= b - 8.3 <= 3.4 and abs(a - cx - sx * (b - 8.3) * .12) <= 1.2 * (1 - (b - 8.3) / 3.6)
        m.paint(lambda x, y, z, inn=inn: z > .3 and inn(x, y), inner)
@item("hat", "ears_black", "Ушки чёрные")
def _(m): ears(m, solid(0x18181B), 0xF472B6)
@item("hat", "ears_white", "Ушки белые")
def _(m): ears(m, solid(0xF4F4F6), 0xF9A8D4)


# ================= КРЫЛЬЯ (спина: начало — шея, вниз −y, спина −z) =================
def ell2(px, py, cx, cy, a, b, ang):
    dx, dy = px - cx, py - cy; c, s_ = math.cos(ang), math.sin(ang)
    u = dx * c + dy * s_; v = -dx * s_ + dy * c
    return (u / a) ** 2 + (v / b) ** 2, u / a
def feather_wing(m, colf, edgef=None, n=9):
    arm = [(1.2, -3.2), (6.2, 2.0), (11.5, 6.5)]
    def B(t):
        if t < .45: k = t / .45; return (arm[0][0] + (arm[1][0] - arm[0][0]) * k, arm[0][1] + (arm[1][1] - arm[0][1]) * k)
        k = (t - .45) / .55; return (arm[1][0] + (arm[2][0] - arm[1][0]) * k, arm[1][1] + (arm[2][1] - arm[1][1]) * k)
    layers = [(0, 1.00, (-4.9, -4.2)), (1, .72, (-4.4, -3.7)), (2, .42, (-3.9, -3.2))]
    for li, lk, (z0, z1) in layers:
        for f in range(n):
            t = (f + .5) / n
            bx, by = B(t)
            ang = math.radians(-96 + 40 * t)
            L = (6.5 + 7.5 * math.sin(t * math.pi * .8)) * lk
            w = .95 + .25 * lk
            cx, cy = bx + math.cos(ang) * L / 2, by + math.sin(ang) * L / 2
            def pred(x, y, z, cx=cx, cy=cy, L=L, w=w, ang=ang, z0=z0, z1=z1):
                if not (z0 <= z <= z1): return False
                e, _ = ell2(x, y, cx, cy, L / 2, w, ang); return e <= 1
            def mat(x, y, z, cx=cx, cy=cy, L=L, w=w, ang=ang, li=li, t=t):
                e, u = ell2(x, y, cx, cy, L / 2, w, ang); sp = (u + 1) / 2
                c = colf(li, t, sp)
                return (edgef(li, t, sp) if edgef else mul(c, .72)) if e > .62 else c
            m.fill(((cx - L / 2 - 1, cy - L / 2 - 1, z0), (cx + L / 2 + 1, cy + L / 2 + 1, z1)), pred, mat, part=1, over=False)
    for a, b in zip(arm, arm[1:]): m.capsule((a[0], a[1], -3.6), (b[0], b[1], -3.6), .75, lambda x, y, z: colf(3, 0, 0), part=1, r2=.55)
    m.mirror_x(1, 2)
    m.capsule((-1.3, -3.4, -2.6), (1.3, -3.4, -2.6), .55, lambda x, y, z: colf(3, 0, 0))
def bat_wing(m, mem, bone, spikes=False):
    R, W = (1.2, -3.0), (6.2, 2.0)
    T = [(13.5, 3.6), (14.2, -3.4), (11.6, -9.0), (6.4, -10.6), (2.0, -8.5)]
    def tri(p, a, b, c):
        d = lambda p1, p2, p3: (p1[0] - p3[0]) * (p2[1] - p3[1]) - (p2[0] - p3[0]) * (p1[1] - p3[1])
        d1, d2, d3 = d(p, a, b), d(p, b, c), d(p, c, a)
        return not ((d1 < 0 or d2 < 0 or d3 < 0) and (d1 > 0 or d2 > 0 or d3 > 0))
    tris = [(W, T[i], T[i + 1]) for i in range(len(T) - 1)] + [(R, W, T[-1])]
    sc = []
    for i in range(len(T) - 1):
        a, b = T[i], T[i + 1]; mx, my = (a[0] + b[0]) / 2, (a[1] + b[1]) / 2
        dx, dy = mx - W[0], my - W[1]; dl = math.hypot(dx, dy)
        L = math.hypot(b[0] - a[0], b[1] - a[1])
        sc.append((mx + dx / dl * L * .55, my + dy / dl * L * .55, L * .68))
    def memb(x, y):
        return any(tri((x, y), *t) for t in tris) and not any((x - cx) ** 2 + (y - cy) ** 2 < r * r for cx, cy, r in sc)
    def mmat(x, y, z):
        d = math.hypot(x - W[0], y - W[1]); return mul(mem, 1.05 - .35 * min(1, d / 12))
    m.slab("xy", (-3.9, -3.3), memb, ((0, -11), (15, 4)), mmat, part=1)
    m.capsule((R[0], R[1], -3.6), (W[0], W[1], -3.6), .7, bone, part=1)
    for t in T: m.capsule((W[0], W[1], -3.6), (t[0], t[1], -3.6), .42, bone, part=1, r2=.25)
    m.cone((W[0], W[1], -3.6), (W[0] - .3, W[1] + 1.8, -3.6), .5, bone, part=1)
    if spikes:
        for k in range(3): m.cone((2 + k * 1.6, -2.4 + k * 1.6, -3.6), (2 + k * 1.6 - .6, -.6 + k * 1.6, -3.6), .45, bone, part=1)
    m.mirror_x(1, 2)
    m.capsule((-1.3, -3.2, -2.6), (1.3, -3.2, -2.6), .55, bone)
@item("back", "wings_angel", "Крылья ангела")
def _(m): feather_wing(m, lambda li, t, s: 0xE4E9F2 if li == 3 else grad([0xD9E2EF, 0xF3F6FB, 0xFFFFFF], (1 - s) * .6 + li * .2))
@item("back", "wings_black", "Чёрные крылья")
def _(m): feather_wing(m, lambda li, t, s: 0x26262C if li == 3 else grad([0x141417, 0x2B2B33, 0x45454F], (1 - s) * .6 + li * .2), lambda li, t, s: 0x0B0B0D)
@item("back", "wings_fire", "Огненные крылья")
def _(m): feather_wing(m, lambda li, t, s: 0x7F1D1D if li == 3 else grad([0xFFF1A8, 0xFBBF24, 0xF97316, 0xDC2626, 0x991B1B], (1 - s) * .7 + li * .15), lambda li, t, s: 0x7C1D0A)
@item("back", "wings_mech", "Мех-крылья")
def _(m): feather_wing(m, lambda li, t, s: 0x1F2937 if li == 3 else grad([0x111827, 0x334155, 0x475569], (1 - s) * .5 + li * .2), lambda li, t, s: 0x22D3EE, n=7)
@item("back", "wings_mech_white", "Белые мех-крылья")
def _(m): feather_wing(m, lambda li, t, s: 0xCBD5E1 if li == 3 else grad([0xCBD5E1, 0xE2E8F0, 0xF8FAFC], (1 - s) * .5 + li * .2), lambda li, t, s: 0x60A5FA, n=7)
@item("back", "wings_bat", "Крылья мыши")
def _(m): bat_wing(m, 0xB91C1C, solid(0x3F0D0D))
@item("back", "wings_dragon", "Крылья дракона")
def _(m): bat_wing(m, 0x7C3AED, solid(0x2E1065), spikes=True)
@item("back", "wings_void", "Крылья бездны")
def _(m): bat_wing(m, 0x312E81, solid(0x111827), spikes=True)
@item("back", "wings_ice", "Ледяные крылья")
def _(m):
    for li, (z0, z1), sc in ((0, (-4.6, -3.9), 1.0), (1, (-4.0, -3.3), .62)):
        for k in range(7):
            ang = math.radians(75 - k * 24); L = (8 + 5 * math.sin(k / 6 * math.pi)) * sc; w = 1.25 * (1.1 - .2 * li)
            ox, oy = 1.4, -2.5
            def pred(x, y, z, ang=ang, L=L, w=w, z0=z0, z1=z1):
                if not (z0 <= z <= z1): return False
                u = (x - ox) * math.cos(ang) + (y - oy) * math.sin(ang); v = -(x - ox) * math.sin(ang) + (y - oy) * math.cos(ang)
                return 0 <= u <= L and abs(v) <= w * (1 - abs(2 * u / L - 1) ** 1.3) * (1 if u > L * .25 else .6 + 1.6 * u / L)
            def mat(x, y, z, ang=ang, L=L):
                u = (x - ox) * math.cos(ang) + (y - oy) * math.sin(ang)
                return grad([0x1D7FD0, 0x4CC0F5, 0xA9E7FF, 0xF2FBFF], u / L)
            m.fill(((0, -15, z0), (15, 12, z1)), pred, mat, part=1, over=False)
    m.mirror_x(1, 2)
@item("back", "cape_void", "Плащ бездны")
def _(m):
    def zc(x, y): return -2.6 - (-y) * .12 - .45 * math.sin(x * 1.5)
    def p(x, y, z):
        if not (-15.5 <= y <= .4): return False
        w = 4.7 + (-y) * .2
        if abs(x) > w: return False
        if y < -14.6 and (int((x + 20) / 1.4) % 2 == 0): return False
        return zc(x, y) - .6 <= z <= zc(x, y)
    def mat(x, y, z):
        k = .78 + .22 * math.cos(x * 1.5)
        c = grad([0x7C3AED, 0x4C1D95, 0x2E1065], -y / 15)
        if math.hypot(x, y + 7) < 2.6 and math.hypot(x, y + 7) > 2.0 and z < zc(x, y) - .3: return 0xC4B5FD
        if (abs(x) + abs(y + 7) < 1.1) and z < zc(x, y) - .3: return 0xE9D5FF
        return mul(c, k)
    m.fill(((-8, -16, -7), (8, 1, -1.5)), p, mat)
    m.cyl("x", (0, -.1, -2.5), .6, -5, 5, gold2(-1, 1))
    for sx in (-1, 1): m.ell((sx * 4.4, -.2, -2.3), .9, gold2(-1, 1))

# ================= РЮКЗАКИ =================
def bag(m, main, dark, emb=None, strap=None, extra=None):
    strap = strap or dark
    m.rbox((-4.2, -11.2, -7.2), (4.2, -1.6, -2.1), 1.3, main)
    m.rbox((-3.3, -9.8, -8.4), (3.3, -5.0, -6.6), .9, dark)
    m.rbox((-4.9, -9.6, -6.4), (-3.9, -6.2, -3.2), .4, dark); m.rbox((3.9, -9.6, -6.4), (4.9, -6.2, -3.2), .4, dark)
    m.torus("z", (0, -1.8, -4.6), 1.5, .35, strap, cut=lambda x, y, z: y >= -1.8)
    m.paint(lambda x, y, z: abs(y + 5.0) < .2 and z < -6.9 and abs(x) < 3.1, mul(dark if isinstance(dark, int) else 0x222222, .55) if isinstance(dark, int) else 0x222222)
    m.box((-.35, -5.7, -8.7), (.35, -4.7, -8.3), 0xD4D4D8)
    for sx in (-1, 1):
        m.capsule((sx * 2.6, -2.2, -2.4), (sx * 2.6, .4, -.6), .45, strap)
        m.capsule((sx * 2.6, .4, -.6), (sx * 2.6, .4, 1.6), .45, strap)
        m.capsule((sx * 2.6, .4, 1.6), (sx * 2.8, -6.5, 2.4), .45, strap)
    if emb:
        for mk, col in emb: m.paint(lambda x, y, z, mk=mk: z < -8.0 and mk(x, y), col)
    if extra: extra(m)
@item("back", "bp_black", "Чёрный рюкзак")
def _(m): bag(m, solid(0x26262C), solid(0x1A1A1F), [(flame_mask(0, -7.9, 1.2), 0xEDE9FE), (flame_core(0, -7.9, 1.2), 0x8B5CF6)])
@item("back", "bp_white", "Белый рюкзак")
def _(m): bag(m, solid(0xF1F1F4), solid(0x2A2A30), [(flame_mask(0, -7.9, 1.2), 0xF4F4F5)], strap=solid(0x2A2A30))
@item("back", "bp_red", "Красный рюкзак")
def _(m): bag(m, solid(0xD62828), solid(0x1C1C21), [(flame_mask(0, -7.9, 1.2), 0xFEE2E2), (flame_core(0, -7.9, 1.2), 0xEF4444)])
@item("back", "bp_purple", "Рюкзак с короной")
def _(m): bag(m, solid(0x5B21B6), solid(0x3B0764), [(crown_mask(0, -7.4, 1.7), 0xDDD6FE)])
@item("back", "bp_gold", "Чёрно-золотой рюкзак")
def _(m): bag(m, solid(0x17171B), solid(0x232329), [(crown_mask(0, -7.4, 1.7), 0xFACC15)], strap=solid(0xB8860B))
@item("back", "bp_lava", "Лавовый рюкзак")
def _(m):
    def lava(x, y, z):
        n = math.sin(x * 2.1 + y * 1.3) * math.sin(y * 2.7 - z * 1.9) + .4 * math.sin(x * 4.3 - y * 3.1)
        return grad([0xFFE08A, 0xF97316, 0xC2410C], abs(n) * 3) if abs(n) < .18 else mul(0x3A2A22, 1 + .1 * n)
    bag(m, lava, solid(0x26201C))
@item("back", "bp_medic", "Аптечка")
def _(m): bag(m, solid(0xDC2626), solid(0xB91C1C), [(lambda x, y: (abs(x) < .75 and abs(y + 7.4) < 2.1) or (abs(x) < 2.1 and abs(y + 7.4) < .75), 0xFFFFFF)], strap=solid(0x27272A))
@item("back", "bp_slime", "Слайм-рюкзак")
def _(m): bag(m, solid(0x4ADE80), solid(0x22C55E), [(lambda x, y: (abs(x + 1.5) < .7 and abs(y + 6.4) < .7) or (abs(x - 1.5) < .7 and abs(y + 6.4) < .7) or (abs(x) < .5 and -9 < y < -7.6) or (abs(x) < 1.2 and -9.0 < y < -8.4), 0x14532D)])
@item("back", "bp_panda", "Рюкзак-панда")
def _(m):
    bag(m, solid(0xF4F4F5), solid(0xE4E4E7), [(lambda x, y: ((x + 1.5) / .9) ** 2 + ((y + 6.5) / 1.2) ** 2 < 1 or ((x - 1.5) / .9) ** 2 + ((y + 6.5) / 1.2) ** 2 < 1, 0x18181B), (lambda x, y: (x / .6) ** 2 + ((y + 8.1) / .4) ** 2 < 1, 0x18181B)], strap=solid(0x18181B))
    for sx in (-1, 1): m.ell((sx * 3.0, -1.6, -5.2), (1.1, 1.1, .8), 0x18181B)
def tail(m, base, tip):
    pts = [(0, -11.5, -2.2, .8), (0, -13.0, -3.6, 1.5), (0, -14.4, -5.6, 2.0), (0, -15.0, -8.0, 2.2), (0, -14.4, -10.4, 2.0), (0, -13.0, -12.0, 1.5), (0, -11.6, -12.6, .7)]
    for a, b in zip(pts, pts[1:]):
        m.capsule(a[:3], b[:3], a[3], lambda x, y, z: (tip if z < -10.6 else base)(x, y, z), r2=b[3])
@item("back", "tail_fox", "Хвост лисы")
def _(m): tail(m, solid(0xEA6A12, .08), solid(0xFAFAF7, .05))
@item("back", "tail_wolf", "Хвост волка")
def _(m): tail(m, solid(0x2A2A30, .1), solid(0xF4F4F5, .05))

# ================= ШЕЯ =================
def collar(m, y0, y1, mat, rx=5.1, rz=3.3, k=.62):
    m.fill(((-rx, y0, -rz), (rx, y1, rz)), lambda x, y, z: k <= (x / rx) ** 2 + (z / rz) ** 2 <= 1, mat)
def knit(c):
    return lambda x, y, z: mul(c, .9 if int((y + 20) / .68) % 2 else 1.0) if int((x + z + 40) / .68) % 2 else mul(c, .95)
def scarf(m, c, long=False):
    collar(m, -3.0, -.2, knit(c))
    n = -12.5 if long else -9.0
    for (x0, x1, zz, bot) in ((.9, 3.3, 3.0, n), (2.2, 4.3, 2.4, n + 1.5)):
        m.rbox((x0, bot, zz - .5), (x1, -2.2, zz + .5), .4, knit(c))
        for k in range(4): m.box((x0 + .2 + k * (x1 - x0 - .4) / 3.5, bot - 1.2, zz - .2), (x0 + .5 + k * (x1 - x0 - .4) / 3.5, bot, zz + .2), mul(c, .8))
    if long:
        m.rbox((-3.8, -11, -3.3), (-1.6, -2.2, -2.5), .4, knit(c))
@item("neck", "scarf_red", "Красный шарф")
def _(m): scarf(m, 0xD12A2A)
@item("neck", "scarf_black", "Чёрный шарф")
def _(m): scarf(m, 0x2B2B31)
@item("neck", "scarf_long", "Длинный шарф")
def _(m): scarf(m, 0xB91C1C, long=True)
def bandana(m, c, dot):
    collar(m, -2.3, -.5, c, k=.7)
    def tri(x, y): return -7.6 <= y <= -1.0 and abs(x) <= 4.4 * (1 - (-1.0 - y) / 6.6)
    def pat(x, y, z):
        if not tri(x * 1.15, y + .5) : return dot
        if (int((x + 20) * 1.1) + int((y + 20) * 1.1)) % 3 == 0 and ((x * 3) % 2 < .9): return dot
        return c
    m.slab("xy", (2.2, 2.9), tri, ((-4.5, -7.6), (4.5, -1)), pat)
@item("neck", "bandana_red", "Бандана красная")
def _(m): bandana(m, 0xB31B1B, 0xF5F5F5)
@item("neck", "bandana_black", "Бандана чёрная")
def _(m): bandana(m, 0x18181B, 0xE5E5E5)
def chain(m, mat, R=.55, r=.22, step=1.0, beads=False, pendant=None):
    pts = []
    N = 400
    for i in range(N):
        th = i / N * 2 * math.pi
        c = math.cos(th)
        pts.append((4.6 * math.sin(th), -.9 - 4.6 * max(0, c) ** 2.2, (2.4 + .5 * max(0, c)) * c - .2))
    acc = 0; last = pts[0]; k = 0
    for p in pts:
        acc += math.dist(p, last); last = p
        if acc >= step:
            acc = 0; k += 1
            if beads: m.ell(p, R, mat)
            else: m.torus("z" if k % 2 else "x", p, R, r, mat)
    if pendant: pendant(m)
@item("neck", "chain_gold", "Золотая цепь")
def _(m): chain(m, gold2(-6, 0), R=.62, r=.26, step=1.05, pendant=lambda m: (m.ell((0, -6.6, 3.0), (1.2, 1.2, .5), gold2(-8, -5)), m.ell((0, -6.6, 3.3), .55, gem(0x8B5CF6, 0, -6.6, 3.3))))
@item("neck", "chain_silver", "Серебряная цепь")
def _(m): chain(m, metal(0x9CA3AF, 0xF4F4F5, -6, 0), R=.55, r=.22, step=.95, pendant=lambda m: [m.ell((x, -6.7 - abs(x) * .6, 3.0), .75, 0xE11D48) for x in (-.6, .6)] + [m.cone((0, -7.0, 3.0), (0, -8.3, 3.0), .9, 0xE11D48)])
@item("neck", "chain_black", "Чётки с крестом")
def _(m): chain(m, solid(0x1F1F24), R=.42, step=.85, beads=True, pendant=lambda m: (m.box((-.3, -10, 2.8), (.3, -6.4, 3.4), metal(0x52525B, 0xA1A1AA, -10, -6)), m.box((-1.2, -7.9, 2.8), (1.2, -7.3, 3.4), metal(0x52525B, 0xA1A1AA, -10, -6))))
def poncho(m, c, emb):
    def f(x, y, z):
        wx = 5.0 + min(2.6, -y * .5); wz = 3.0 + min(.8, -y * .15)
        return ((abs(x) / wx) ** 4 + (abs(z) / wz) ** 4) ** .25
    def p(x, y, z):
        if not (-7.5 <= y <= .8): return False
        v = f(x, y, z)
        if y > 0: return v <= 1 and (x / 3.9) ** 2 + (z / 2.2) ** 2 > 1
        return 1 - .7 / 6 <= v <= 1
    m.fill(((-8, -7.6, -4.2), (8, .9, 4.2)), p, lambda x, y, z: mul(c, .85) if y < -6.8 else c)
    m.paint(lambda x, y, z: z > 2.5 and crown_mask(0, -3.4, 1.9)(x, y), emb)
    collar(m, .3, 1.5, mul(c, .9), rx=4.6, rz=2.9, k=.55)
@item("neck", "poncho_black", "Чёрная накидка")
def _(m): poncho(m, 0x1C1C21, 0xF4F4F5)
@item("neck", "poncho_white", "Белая накидка")
def _(m): poncho(m, 0xF1F1F4, 0x18181B)

# ================= ПИТОМЦЫ НА ПЛЕЧЕ =================
def pet(name, title):
    def deco(fn):
        def wrap(m):
            fn(m)
            m.v = {k: (c, 3) for k, (c, p) in m.v.items()}
        return item("pet", name, title, dx=6.2)(wrap)
    return deco
def face_paint(m, z0, shapes):
    for mk, col in shapes: m.paint(lambda x, y, z, mk=mk: z > z0 and mk(x, y), col)
def oval(cx, cy, rx, ry): return lambda x, y: ((x - cx) / rx) ** 2 + ((y - cy) / ry) ** 2 <= 1
def mini_crown(m, y, R=1.6, gemc=0xE11D48):
    G2 = gold2(y, y + 2)
    m.cyl("y", (0, 0, 0), R, y, y + .9, G2, rin=R - .55)
    for i in range(5):
        a = i / 5 * 2 * math.pi
        m.cone((math.sin(a) * (R - .25), y + .8, math.cos(a) * (R - .25)), (math.sin(a) * (R - .2), y + 2.0, math.cos(a) * (R - .2)), .5, G2)
    m.ell((0, y + .45, R), .4, gem(gemc, 0, y + .45, R))
def mini_wing(m, mat, y=3.6, bat=False):
    for sx in (-1, 1):
        if bat:
            m.slab("xy", (-2.2, -1.7), lambda x, y_, sx=sx: 0 <= sx * x - 1.4 <= 3.6 and y - 1.6 + (sx * x - 1.4) * .35 <= y_ <= y + 1.2 + (sx * x - 1.4) * .5 and not ((sx * x - 2.6) ** 2 + (y_ - y + 2.2) ** 2 < 1.2), ((-6, y - 3), (6, y + 4)), mat)
        else:
            for k in range(3):
                m.ell((sx * (2.4 + k * .8), y + .6 - k * .5, -1.9), (1.4 - k * .25, .55, .4), mat)
@pet("pet_panda", "Панда")
def _(m):
    W, B = 0xF5F5F5, 0x1C1C20
    m.ell((0, 2.2, 0), (2.3, 2.3, 2.0), W)
    for sx in (-1, 1):
        m.capsule((sx * 1.9, 3.2, .4), (sx * 1.7, 1.4, 1.6), .8, B); m.ell((sx * 1.2, .7, 1.1), (.95, .75, 1.05), B)
    m.rbox((-2.9, 4.0, -2.3), (2.9, 9.0, 2.5), 1.25, W)
    for sx in (-1, 1): m.ell((sx * 2.3, 8.9, -.2), (1.0, 1.0, .7), B)
    face_paint(m, 1.6, [(oval(-1.2, 6.6, .75, 1.0), B), (oval(1.2, 6.6, .75, 1.0), B), (oval(-1.1, 6.85, .28, .3), 0xFFFFFF), (oval(1.3, 6.85, .28, .3), 0xFFFFFF)])
    m.ell((0, 5.5, 2.3), (1.2, .85, .55), W); m.ell((0, 5.75, 2.75), (.48, .32, .3), B)
@pet("pet_bear", "Мишка")
def _(m):
    Bc, T, Rd = 0x8A5A2E, 0xD2A679, 0xC81E1E
    m.ell((0, 2.2, 0), (2.3, 2.3, 2.0), Bc); m.ell((0, 2.0, 1.2), (1.4, 1.5, .9), T)
    for sx in (-1, 1):
        m.capsule((sx * 2.0, 3.2, .4), (sx * 1.8, 1.4, 1.5), .75, Bc); m.ell((sx * 1.2, .7, 1.1), (.95, .75, 1.05), Bc)
        m.ell((sx * 1.2, .65, 1.9), (.55, .5, .25), T)
    m.rbox((-2.8, 4.0, -2.3), (2.8, 8.8, 2.4), 1.3, Bc)
    for sx in (-1, 1): m.ell((sx * 2.2, 8.7, -.2), (1.0, 1.0, .7), Bc); m.ell((sx * 2.2, 8.75, .3), (.55, .55, .35), T)
    m.ell((0, 5.6, 2.2), (1.3, 1.0, .7), T); m.ell((0, 6.05, 2.85), (.5, .35, .3), 0x2A1A10)
    face_paint(m, 1.8, [(oval(-1.1, 6.8, .35, .42), 0x1A1210), (oval(1.1, 6.8, .35, .42), 0x1A1210)])
    m.torus("y", (0, 4.0, 0), 2.1, .55, Rd); m.rbox((.6, 1.4, 1.9), (1.8, 4.0, 2.6), .3, Rd)
@pet("pet_penguin", "Король-пингвин")
def _(m):
    K, Wt, O = 0x1E1E24, 0xF5F5F5, 0xF59E0B
    m.ell((0, 2.6, 0), (2.3, 2.7, 2.1), K); m.paint(lambda x, y, z: z > .9 and (x / 1.7) ** 2 + ((y - 2.4) / 2.4) ** 2 < 1, Wt)
    m.ell((0, 6.4, 0), (2.4, 2.3, 2.2), K)
    face_paint(m, 1.0, [(oval(-.8, 6.4, .9, 1.0), Wt), (oval(.8, 6.4, .9, 1.0), Wt), (oval(-.75, 6.6, .3, .35), 0x111111), (oval(.75, 6.6, .3, .35), 0x111111)])
    m.cone((0, 5.9, 2.0), (0, 5.6, 3.5), .55, O)
    for sx in (-1, 1):
        m.ell((sx * .9, .3, 1.3), (.7, .35, 1.0), O); m.capsule((sx * 2.2, 4.0, 0), (sx * 2.7, 1.6, .3), .5, K)
    mini_crown(m, 8.3)
@pet("pet_duck", "Утка с цепью")
def _(m):
    Y, O = 0xFDE047, 0xF97316
    m.ell((0, 2.4, 0), (2.4, 2.3, 2.3), Y); m.ell((0, 6.2, .2), (2.2, 2.2, 2.0), 0xFFFBEB)
    m.rbox((-1.3, 5.2, 1.6), (1.3, 6.0, 3.8), .35, O)
    face_paint(m, 1.0, [(oval(-.9, 6.9, .3, .38), 0x111111), (oval(.9, 6.9, .3, .38), 0x111111)])
    for sx in (-1, 1): m.ell((sx * 2.3, 2.8, -.3), (.6, 1.3, 1.4), mul(Y, .92)); m.ell((sx * .9, .2, 1.2), (.7, .3, 1.0), O)
    chain_ring = gold2(3.5, 4.5)
    for i in range(14):
        a = i / 14 * 2 * math.pi; m.torus("x" if i % 2 else "z", (math.sin(a) * 2.0, 4.0 - .5 * max(0, math.cos(a)), math.cos(a) * 1.9), .38, .16, chain_ring)
    mini_crown(m, 8.2, R=1.4)
@pet("pet_frog", "Король-лягушка")
def _(m):
    Gr, Lg = 0x22A84A, 0x86EFAC
    m.ell((0, 2.4, 0), (2.6, 2.4, 2.3), Gr); m.ell((0, 5.2, .3), (2.9, 2.0, 2.4), Gr)
    m.paint(lambda x, y, z: z > 1.0 and y < 4.0 and (x / 1.8) ** 2 + ((y - 2.2) / 1.9) ** 2 < 1, Lg)
    for sx in (-1, 1):
        m.ell((sx * 1.6, 7.0, .6), 1.15, Gr); m.ell((sx * 1.65, 7.15, 1.5), (.55, .6, .4), 0xFFFFFF); m.ell((sx * 1.7, 7.15, 1.85), (.3, .35, .2), 0x111111)
        m.ell((sx * 1.6, .4, 1.4), (1.0, .4, 1.2), mul(Gr, .9))
    face_paint(m, 1.9, [(lambda x, y: abs(y - (4.7 + .08 * x * x)) < .18 and abs(x) < 1.8, 0x14532D), (oval(-1.9, 5.0, .4, .3), 0xF9A8D4), (oval(1.9, 5.0, .4, .3), 0xF9A8D4)])
    mini_crown(m, 6.6, R=1.2)
@pet("pet_cat", "Белый котик")
def _(m):
    W, P, Rd = 0xFAFAFA, 0xF9A8D4, 0xD62828
    m.ell((0, 2.2, 0), (2.1, 2.2, 2.0), W)
    for sx in (-1, 1): m.ell((sx * 1.1, .6, 1.2), (.8, .6, .9), W)
    m.rbox((-2.8, 4.0, -2.2), (2.8, 8.6, 2.4), 1.2, W)
    for sx in (-1, 1):
        m.cone((sx * 1.8, 8.0, 0), (sx * 2.2, 10.4, 0), 1.15, W); m.paint(lambda x, y, z, sx=sx: z > .45 and 8.4 < y < 9.7 and abs(x - sx * 1.95) < .55 * (1 - (y - 8.4) / 1.5), P)
    face_paint(m, 1.9, [(oval(-1.15, 6.6, .38, .5), 0x1E3A8A), (oval(1.15, 6.6, .38, .5), 0x1E3A8A), (oval(-1.1, 6.75, .14, .16), 0xFFFFFF), (oval(1.2, 6.75, .14, .16), 0xFFFFFF), (oval(0, 5.7, .32, .22), 0xF472B6), (oval(-1.9, 5.4, .45, .3), P), (oval(1.9, 5.4, .45, .3), P)])
    m.torus("y", (0, 4.0, 0), 2.1, .55, Rd); m.rbox((-1.8, 1.6, 1.9), (-.6, 4.0, 2.6), .3, Rd)
    for a, b in (((1.6, 1.2, -1.6), (3.0, 2.6, -2.0)), ((3.0, 2.6, -2.0), (3.2, 4.8, -1.8)), ((3.2, 4.8, -1.8), (2.6, 6.0, -1.5))): m.capsule(a, b, .55, W)
@pet("pet_slime", "Слайм")
def _(m):
    m.rbox((-2.4, 0, -2.0), (2.4, 4.8, 2.8), .9, lambda x, y, z: mix(0x22C55E, 0x86EFAC, (y / 4.8) * .6))
    face_paint(m, 2.4, [(lambda x, y: (.7 <= abs(x) <= 1.7 and 2.6 <= y <= 3.6), 0x14532D), (lambda x, y: abs(x) < .6 and 1.1 <= y <= 1.7, 0x14532D)])
@pet("pet_dragon", "Дракончик")
def _(m):
    K = solid(0x1E1E26); Pp = 0xC084FC
    m.ell((0, 2.4, 0), (2.2, 2.4, 2.1), K); m.paint(lambda x, y, z: z > .9 and (x / 1.4) ** 2 + ((y - 2.2) / 2.0) ** 2 < 1, 0x3F3F4A)
    m.rbox((-2.4, 4.0, -2.0), (2.4, 8.0, 2.2), 1.0, K); m.rbox((-1.4, 4.4, 1.5), (1.4, 6.4, 3.8), .6, K)
    face_paint(m, 1.4, [(lambda x, y: 1.0 <= abs(x) <= 2.0 and 6.6 <= y <= 7.2, Pp)])
    m.ell((-.7, 5.9, 3.85), .2, 0x111111); m.ell((.7, 5.9, 3.85), .2, 0x111111)
    for sx in (-1, 1): m.cone((sx * 1.4, 7.6, -.8), (sx * 1.9, 10.0, -2.0), .5, 0x52525B); m.ell((sx * 1.1, .6, 1.0), (.8, .6, .9), K)
    mini_wing(m, solid(0x2E2E38), bat=True)
    for k in range(4): m.cone((0, 7.6 - k * 1.8, -1.8 - (k > 1) * .4), (0, 8.2 - k * 1.8, -2.8 - (k > 1) * .4), .35, 0x7C3AED)
    m.capsule((0, 1.0, -1.8), (1.6, .4, -3.6), .6, K, r2=.3)
@pet("pet_angel", "Ангелочек")
def _(m):
    W = solid(0xF8FAFC)
    m.rbox((-2.0, 0, -1.7), (2.0, 3.6, 1.9), .8, W); m.rbox((-2.7, 3.6, -2.3), (2.7, 8.4, 2.5), 1.1, W)
    face_paint(m, 1.9, [(oval(-1.1, 6.3, .3, .42), 0x1F2937), (oval(1.1, 6.3, .3, .42), 0x1F2937), (oval(-1.8, 5.3, .5, .3), 0xF9A8D4), (oval(1.8, 5.3, .5, .3), 0xF9A8D4)])
    m.torus("y", (0, 9.6, 0), 1.6, .32, gold2(9, 10.2))
    mini_wing(m, solid(0xFFFFFF), y=4.0)
@pet("pet_devil", "Чертёнок")
def _(m):
    Rd = solid(0xC81E1E)
    m.ell((0, 2.3, 0), (2.1, 2.3, 2.0), Rd); m.rbox((-2.6, 4.0, -2.1), (2.6, 8.4, 2.3), 1.1, Rd)
    face_paint(m, 1.8, [(oval(-1.05, 6.4, .42, .45), 0xFDE047), (oval(1.05, 6.4, .42, .45), 0xFDE047), (oval(-1.0, 6.4, .15, .35), 0x111111), (oval(1.1, 6.4, .15, .35), 0x111111), (lambda x, y: abs(y - (5.1 - .05 * x * x)) < .16 and abs(x) < 1.1, 0x3F0D0D)])
    for sx in (-1, 1): m.cone((sx * 1.7, 7.9, 0), (sx * 2.6, 10.2, -.4), .6, 0x2A2A30); m.ell((sx * 1.1, .6, 1.0), (.8, .6, .9), Rd)
    mini_wing(m, solid(0x6B1010), bat=True)
    m.capsule((0, 1.2, -1.8), (1.8, 2.4, -3.2), .3, Rd); m.cone((1.8, 2.4, -3.2), (2.4, 3.3, -3.6), .65, 0x2A2A30)

if __name__ == "__main__":
    json.dump(CAT, open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "catalog.json"), "w"), ensure_ascii=False)
