"""2D 涂鸦风前景素材：平涂渐变、深色粗描边、白色高光。

每个素材的坐标框 (l, t, r, b) 和原点与游戏里的摆放代码一致（脚底或关节在原点，面朝右，单位为设计坐标）。
"""
import math
import random

import skia

INK = 0x2D2D26
LINE = 2.3


def C(rgb, a=1.0):
    return skia.ColorSetARGB(int(round(a * 255)), (rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255)


def fill(cv, path, color, a=1.0, grad=None):
    """color 为单色或 (顶色, 底色)；grad 指定渐变的两个端点。"""
    p = skia.Paint(AntiAlias=True)
    if isinstance(color, (tuple, list)):
        b = path.getBounds()
        g0, g1 = grad or ((b.left(), b.top()), (b.left(), b.bottom()))
        p.setShader(skia.GradientShader.MakeLinear(
            [skia.Point(*g0), skia.Point(*g1)], [C(c, a) for c in color]))
    else:
        p.setColor(C(color, a))
    cv.drawPath(path, p)


def stroke(cv, path, color=INK, w=LINE, a=1.0):
    p = skia.Paint(AntiAlias=True, Style=skia.Paint.kStroke_Style, StrokeWidth=w,
                   StrokeCap=skia.Paint.kRound_Cap, StrokeJoin=skia.Paint.kRound_Join, Color=C(color, a))
    cv.drawPath(path, p)


def shape(cv, path, color, w=LINE, grad=None):
    fill(cv, path, color, grad=grad)
    if w:
        stroke(cv, path, w=w)


def poly(pts, close=True):
    p = skia.Path()
    p.moveTo(*pts[0])
    for q in pts[1:]:
        p.lineTo(*q)
    if close:
        p.close()
    return p


def smooth(pts, close=True, k=1 / 6):
    """过给定点的圆滑曲线（Catmull-Rom）。"""
    n = len(pts)
    p = skia.Path()
    p.moveTo(*pts[0])
    last = n if close else n - 1
    for i in range(last):
        p0 = pts[(i - 1) % n] if close or i > 0 else pts[0]
        p1 = pts[i]
        p2 = pts[(i + 1) % n]
        p3 = pts[(i + 2) % n] if close or i + 2 < n else pts[-1]
        p.cubicTo(p1[0] + (p2[0] - p0[0]) * k, p1[1] + (p2[1] - p0[1]) * k,
                  p2[0] - (p3[0] - p1[0]) * k, p2[1] - (p3[1] - p1[1]) * k, p2[0], p2[1])
    if close:
        p.close()
    return p


def curve(*pts):
    """3 点二次或 4 点三次开曲线。"""
    p = skia.Path()
    p.moveTo(*pts[0])
    if len(pts) == 3:
        p.quadTo(*pts[1], *pts[2])
    elif len(pts) == 4:
        p.cubicTo(*pts[1], *pts[2], *pts[3])
    else:
        for q in pts[1:]:
            p.lineTo(*q)
    return p


def oval(cx, cy, rx, ry, rot=0):
    p = skia.Path()
    p.addOval(skia.Rect(cx - rx, cy - ry, cx + rx, cy + ry))
    if rot:
        m = skia.Matrix()
        m.setRotate(rot, cx, cy)
        p.transform(m)
    return p


def union(*paths):
    r = paths[0]
    for q in paths[1:]:
        r = skia.Op(r, q, skia.PathOp.kUnion_PathOp)
    return r


def inter(a, b):
    return skia.Op(a, b, skia.PathOp.kIntersect_PathOp)


def clipped(cv, clip, path, color, a=1.0):
    cv.save()
    cv.clipPath(clip, doAntiAlias=True)
    fill(cv, path, color, a)
    cv.restore()


def shine(cv, *pts, w=2.6, a=0.8):
    stroke(cv, curve(*pts), 0xFFFFFF, w, a)


def dot(cv, x, y, r, color=INK, a=1.0):
    cv.drawCircle(x, y, r, skia.Paint(AntiAlias=True, Color=C(color, a)))


def line(cv, x1, y1, x2, y2, w=LINE, color=INK, a=1.0):
    stroke(cv, poly([(x1, y1), (x2, y2)], close=False), color, w, a)


def scallop(p, x0, y0, x1, y1, n, depth):
    """从当前点（应为 (x0,y0)）向 (x1,y1) 画一排向下鼓的小圆弧。"""
    for i in range(n):
        u0, u1 = i / n, (i + 1) / n
        ax, ay = x0 + (x1 - x0) * u0, y0 + (y1 - y0) * u0
        bx, by = x0 + (x1 - x0) * u1, y0 + (y1 - y0) * u1
        p.quadTo((ax + bx) / 2, (ay + by) / 2 + depth * 2, bx, by)


def eye(cv, x, y, r):
    dot(cv, x, y, r, INK)
    dot(cv, x + r * 0.34, y - r * 0.38, r * 0.36, 0xFFFFFF)


SNOW = (0xFFFFFF, 0xD9ECFA)

# ---------------------------------------------------------------- 松、石、桩、雪人

PINE_HEIGHT = (150, 188, 126, 214)


def pine(kind):
    hh = PINE_HEIGHT[kind]
    greens = [(0x9EDC6C, 0x46A04F), (0x74CFB2, 0x2D8777), (0xB4DF62, 0x5C9C3A), (0x6FBF72, 0x2F7450)][kind]
    n = (4, 5, 3, 5)[kind]
    wide = (0.34, 0.27, 0.42, 0.26)[kind]

    def draw(cv):
        trunk = poly([(-7, -hh * 0.3), (7, -hh * 0.3), (9, 7), (-9, 7)])
        shape(cv, trunk, (0xA9713F, 0x6E4526))
        line(cv, -2, -hh * 0.14, -3, 0, 1.4, a=0.6)
        for i in range(n):
            f = i / (n - 1)
            base = -hh * (0.17 + 0.56 * f)
            top = base - hh * (0.34 - 0.08 * f)
            if i == n - 1:
                top = -hh
            w = hh * wide * (1 - 0.56 * f)
            p = skia.Path()
            p.moveTo(0, top)
            p.cubicTo(w * 0.16, top + (base - top) * 0.45, w * 0.55, base - (base - top) * 0.2, w, base)
            scallop(p, w, base, -w, base, max(3, int(w / 9)), 4.6)
            p.cubicTo(-w * 0.55, base - (base - top) * 0.2, -w * 0.16, top + (base - top) * 0.45, 0, top)
            p.close()
            fill(cv, p, greens)
            shade = poly([(w * 0.12, top), (w * 1.3, base - 2), (w * 1.3, base + 20), (w * 0.3, base + 20)])
            clipped(cv, p, shade, 0x14402F, 0.2)
            stroke(cv, p)
            # 枝上的雪帽
            sy = top + (base - top) * (0.52 if i < n - 1 else 0.46)
            sw = w * 0.56
            cap = skia.Path()
            cap.moveTo(0, top - 1)
            cap.cubicTo(sw * 0.3, top + (sy - top) * 0.45, sw * 0.62, sy - 8, sw, sy)
            scallop(cap, sw, sy, -sw, sy, max(2, int(sw / 8)), 3.6)
            cap.cubicTo(-sw * 0.62, sy - 8, -sw * 0.3, top + (sy - top) * 0.45, 0, top - 1)
            cap.close()
            shape(cv, cap, SNOW, 1.7)
            line(cv, -w * 0.62, base - 4, -w * 0.4, base - 9, 1.6, 0xFFFFFF, 0.55)

    return (-100, -hh - 20, 100, 16), draw


def rock(kind):
    def draw(cv):
        r = random.Random(600 + kind)
        rr, n = 30, 6
        top = []
        for i in range(n + 1):
            an = math.pi + math.pi * i / n
            rad = rr * r.uniform(0.9, 1.16)
            top.append((math.cos(an) * rad * 1.14, math.sin(an) * rad * 1.1 + (3 if i in (0, n) else 0)))
        pts = top + [(rr * 1.18, 9), (-rr * 1.16, 9)]
        body = poly(pts)
        fill(cv, body, (0xC6CFE2, 0x76819C))
        clipped(cv, body, poly([(rr * 0.15, -rr * 1.3), (rr * 1.5, -rr * 0.3), (rr * 1.5, 16), (rr * 0.42, 16)]),
                0x3F4763, 0.34)
        stroke(cv, body, w=2.6)
        stroke(cv, curve((rr * 0.18, -rr * 0.5), (rr * 0.36, -rr * 0.18), (rr * 0.22, 2)), w=1.6)
        stroke(cv, curve((-rr * 0.55, -rr * 0.12), (-rr * 0.38, 0), (-rr * 0.46, 7)), w=1.4)
        cap = skia.Path()
        a, b, c = top[1], top[n // 2], top[n - 2]
        cap.moveTo(*top[1])
        for q in top[2:n - 1]:
            cap.lineTo(*q)
        scallop(cap, c[0], c[1], a[0], a[1] + 1, 4, 4.5)
        cap.close()
        shape(cv, cap, SNOW, 2.0)
        shine(cv, (-rr * 0.86, -rr * 0.12), (-rr * 0.82, -rr * 0.4), (-rr * 0.66, -rr * 0.55), w=2.8, a=0.65)

    return (-46, -50, 48, 14), draw


def stump():
    def draw(cv):
        trunk = poly([(-19, -24), (20, -24), (21, -4), (31, 8), (13, 6), (2, 10), (-8, 7), (-29, 9), (-20, -5)])
        shape(cv, trunk, (0xB57A47, 0x7A4B29), 2.5)
        for x, y0, y1 in ((-11, -17, -3), (-3, -15, 3), (7, -18, 0), (13, -9, 2)):
            line(cv, x, y0, x + 1, y1, 1.6, a=0.65)
        branch = poly([(16, -15), (31, -27), (37, -33), (39, -28), (33, -23), (21, -8)])
        shape(cv, branch, (0xA66E40, 0x7A4B29), 2.0)
        top = oval(0.5, -24, 20, 7)
        shape(cv, top, 0xF2CE95, 2.2)
        stroke(cv, oval(1, -24, 12.5, 4.2), 0xB07A46, 1.4)
        stroke(cv, oval(2, -24, 5, 1.7), 0xB07A46, 1.3)
        cap = smooth([(-22, -25), (-17, -35), (-6, -38), (4, -34), (9, -27), (0, -24), (-6, -21), (-10, -24),
                      (-16, -19), (-20, -22)])
        shape(cv, cap, SNOW, 1.8)
        # 一朵小蘑菇
        shape(cv, poly([(22, 0), (26, 0), (27, 9), (21, 9)]), 0xFFF2D8, 1.5)
        shroom = curve((15, 1), (17, -10), (31, -10), (33, 1))
        shroom.close()
        shape(cv, shroom, (0xFF6B57, 0xD63B35), 1.7)
        dot(cv, 21, -4, 1.7, 0xFFFFFF)
        dot(cv, 27, -2, 1.4, 0xFFFFFF)

    return (-36, -48, 42, 14), draw


def snowman(kind):
    scarf = ((0xFF6A55, 0xD63C36), (0x52C79B, 0x22936F), (0xA98AE8, 0x7350C4))[kind]

    def draw(cv):
        line(cv, -15, -42, -38, -58, 3.4, 0x6B4428)
        line(cv, -29, -52, -40, -48, 2.4, 0x6B4428)
        line(cv, 15, -42, 38, -56, 3.4, 0x6B4428)
        line(cv, 30, -51, 33, -62, 2.4, 0x6B4428)
        for cx, cy, rx, ry in ((0, -22, 26, 24.5), (0, -58, 18, 17)):
            ball = oval(cx, cy, rx, ry)
            fill(cv, ball, 0xFFFFFF)
            clipped(cv, ball, skia.Op(ball, oval(cx - rx * 0.3, cy - ry * 0.34, rx * 1.05, ry * 1.02),
                                      skia.PathOp.kDifference_PathOp), 0xBFDDF4)
            stroke(cv, ball, w=2.4)
        eye(cv, -4, -63, 2.9)
        eye(cv, 8.5, -63, 2.9)
        dot(cv, -10, -56, 3.2, 0xFF9C9C, 0.6)
        dot(cv, 13, -54, 2.6, 0xFF9C9C, 0.6)
        shape(cv, poly([(1, -60), (21, -55.5), (1, -53)]), (0xFFAA3D, 0xF07B1F), 1.6)
        stroke(cv, curve((-5, -50), (1, -46.5), (7, -50)), w=1.6)
        band = smooth([(-17, -47), (0, -44), (17, -47), (16, -38), (0, -34), (-16, -38)])
        shape(cv, band, scarf, 2.0)
        tail = poly([(-10, -37), (-1, -36), (-6, -18), (-18, -20)])
        shape(cv, tail, scarf, 2.0)
        line(cv, -13, -24, -15, -19, 1.4, 0xFFFFFF, 0.8)
        dot(cv, 7, -27, 2.8)
        dot(cv, 8, -16, 2.8)
        if kind == 0:  # 小铁桶
            shape(cv, poly([(-11, -90), (10, -92), (15, -72), (-14, -70)]), (0xFF7B66, 0xD8423A), 2.2)
            line(cv, -16, -70, 17, -73, 4.0)
            shine(cv, (-7, -86), (-8, -80), (-9, -76), w=2.0)
        elif kind == 1:  # 毛线帽
            hat = curve((-17, -69), (-16, -93), (16, -93), (17, -70))
            hat.close()
            shape(cv, hat, (0x6FC3F2, 0x3A8FD0), 2.2)
            shape(cv, smooth([(-18, -73), (0, -77), (18, -74), (18, -68), (0, -70), (-18, -67)]), 0xFFF3E0, 1.9)
            shape(cv, oval(0, -88, 6, 6), 0xFFF3E0, 1.9)
        else:  # 草帽
            crown = curve((-12, -73), (-10, -93), (11, -93), (13, -74))
            crown.close()
            shape(cv, crown, (0xFFD97A, 0xE0A83E), 2.2)
            shape(cv, oval(0, -73, 25, 5.2, -3), (0xFFD97A, 0xE0A83E), 2.2)
            line(cv, -11, -79, 12, -80, 3.4, 0xD63C36)

    return (-44, -96, 44, 8), draw


# ---------------------------------------------------------------- 小屋（宽 300、檐高 82、脊高 130）


def cabin():
    def draw(cv):
        wall = poly([(16, 42), (16, -62), (150, -105), (284, -62), (284, 42)])
        fill(cv, wall, (0xE7AE6C, 0xB06F3D))
        clipped(cv, wall, poly([(10, -62), (150, -110), (290, -62), (290, -40), (150, -86), (10, -40)]), 0x5A2E18, 0.3)
        cv.save()
        cv.clipPath(wall, doAntiAlias=True)
        for i in range(7):
            y = -50 + i * 15
            stroke(cv, curve((12, y + 1), (150, y - 2), (288, y + 1)), 0x8A5530, 2.0)
        for x, y in ((60, -35), (140, -5), (170, -65), (250, -20), (118, -50)):
            stroke(cv, oval(x, y, 5, 2.4), 0x8A5530, 1.3)
        cv.restore()
        stroke(cv, wall, w=2.8)
        for x, y in ((14, -64), (145, -100), (277, -64)):
            shape(cv, poly([(x, y), (x + 9, y), (x + 10, 42), (x - 1, 42)]), (0x9C6236, 0x6E4124), 2.2)
        r = random.Random(12)
        for i in range(20):
            x, y = 18 + i * 13.8, 16 + r.uniform(-3, 4) + (i % 2) * 9
            stone = oval(x, y, r.uniform(9, 12.5), r.uniform(6, 8))
            shape(cv, stone, (0xC9CEDB, 0x8C93A8), 2.0)
            line(cv, x - 5, y - 3, x - 1, y - 5, 1.6, 0xFFFFFF, 0.7)
        chimney = poly([(220, -142), (246, -142), (246, -86), (220, -86)])
        shape(cv, chimney, (0xE0745C, 0xB0483A), 2.5)
        for y in (-130, -116, -102):
            line(cv, 220, y, 246, y, 1.5, 0x7E2F28)
        line(cv, 232, -130, 232, -116, 1.5, 0x7E2F28)
        line(cv, 228, -116, 228, -102, 1.5, 0x7E2F28)
        shape(cv, smooth([(215, -141), (217, -152), (232, -156), (249, -151), (251, -142), (240, -139), (233, -143),
                          (224, -137)]), SNOW, 2.0)
        roof = poly([(-24, -52), (-8, -70), (150, -122), (308, -70), (324, -52), (298, -56), (150, -100), (2, -56)])
        shape(cv, roof, (0xF07265, 0xBE3F3C), 2.8)
        snow = skia.Path()
        top = [(-20, -65), (-4, -81), (40, -94), (92, -109), (150, -132), (208, -109), (262, -93), (304, -81),
               (320, -65)]
        snow.moveTo(*top[0])
        for q in top[1:]:
            snow.lineTo(*q)
        low = [(298, -68), (262, -76), (222, -86), (188, -101), (150, -113), (112, -101), (80, -88), (38, -77),
               (0, -67), (-20, -65)]
        prev = top[-1]
        for q in low:
            scallop(snow, prev[0], prev[1], q[0], q[1], 2, 3.6)
            prev = q
        snow.close()
        shape(cv, snow, SNOW, 2.5)
        shine(cv, (20, -84), (70, -97), (128, -117), w=3.4)
        r = random.Random(3)
        for i in range(13):
            x = 8 + i * 23 + r.uniform(-6, 6)
            y = -66 - x / 150 * 43 if x < 150 else -109 + (x - 150) / 150 * 43
            ice = poly([(x - 3, y), (x + 3, y), (x + r.uniform(-0.5, 0.5), y + r.uniform(9, 19))])
            shape(cv, ice, 0xCDEBFF, 1.4)

    return (-32, -168, 332, 46), draw


def door():
    def draw(cv):
        d = skia.Path()
        d.moveTo(188, 14)
        d.lineTo(188, -32)
        d.cubicTo(188, -54, 222, -54, 222, -32)
        d.lineTo(222, 14)
        d.close()
        shape(cv, d, (0xA5663A, 0x6E3F22), 2.6)
        for x in (199, 211):
            line(cv, x, -44, x, 12, 1.4, 0x4A2815)
        dot(cv, 214, -15, 2.6, 0xFFD34D)
        stroke(cv, oval(214, -15, 2.6, 2.6), w=1.2)
        for x in (176, 225):
            shape(cv, poly([(x, -44), (x + 9, -44), (x + 9, 10), (x, 10)]), (0xFF6A55, 0xD63C36), 1.8)
            for i in range(4):
                dot(cv, x + 4.5, -35 + i * 12, 2.5, 0xFFD34D)
        shape(cv, poly([(190, -63), (220, -63), (220, -53), (190, -53)]), (0xFF6A55, 0xD63C36), 1.8)
        for i in range(3):
            dot(cv, 196 + i * 9, -58, 2.2, 0xFFD34D)

    return (172, -66, 240, 20), draw


def window():
    def draw(cv):
        shape(cv, poly([(52, -48), (122, -48), (122, -2), (52, -2)]), (0x9C6236, 0x6E4124), 2.4)
        glass = poly([(58, -42), (116, -42), (116, -8), (58, -8)])
        shape(cv, glass, (0xFFF3B0, 0xFFC45C), 1.8)
        clipped(cv, glass, smooth([(56, -46), (76, -44), (66, -24), (56, -14)]), 0xFF7E62, 0.9)
        clipped(cv, glass, smooth([(118, -46), (98, -44), (108, -24), (118, -14)]), 0xFF7E62, 0.9)
        line(cv, 87, -42, 87, -8, 3.0, 0x6E4124)
        line(cv, 58, -26, 116, -26, 3.0, 0x6E4124)
        stroke(cv, glass, w=1.8)
        shape(cv, smooth([(48, -2), (66, -7), (88, -3), (108, -7), (126, -2), (124, 4), (50, 4)]), SNOW, 1.8)
        line(cv, 62, -37, 68, -38, 2.0, 0xFFFFFF, 0.9)

    return (40, -54, 136, 8), draw


def lantern():
    def draw(cv):
        line(cv, 38, -68, 38, -58, 2.0)
        body = oval(38, -42, 15, 17)
        shape(cv, body, (0xFF7560, 0xD8322F), 2.3)
        for rx in (7, 13):
            clipped(cv, body, skia.Op(oval(38, -42, rx + 0.8, 18), oval(38, -42, rx - 0.8, 18),
                                      skia.PathOp.kDifference_PathOp), 0x8E1C1F, 0.55)
        for y in (-60, -28):
            shape(cv, poly([(30, y), (46, y), (46, y + 5), (30, y + 5)]), (0xFFDF66, 0xE8A52A), 1.8)
        for x in (33, 38, 43):
            line(cv, x, -23, x + (x - 38) * 0.3, -14, 1.8, 0xE0433A)
        shine(cv, (28, -46), (29, -52), (33, -55), w=2.4)

    return (20, -70, 56, -12), draw


# ---------------------------------------------------------------- 铃铛与道具


def bell():
    def draw(cv):
        stroke(cv, oval(0, -13.5, 3.6, 3.4), w=2.2)
        b = skia.Path()
        b.moveTo(-12.6, 8)
        b.cubicTo(-8.6, 4, -11, -12, 0, -12)
        b.cubicTo(11, -12, 8.6, 4, 12.6, 8)
        b.quadTo(0, 12, -12.6, 8)
        b.close()
        shape(cv, b, (0xFFE665, 0xF5A11C), 2.4)
        dot(cv, 0, 13, 3.4, 0xF5A11C)
        stroke(cv, oval(0, 13, 3.4, 3.4), w=1.8)
        stroke(cv, curve((-9.6, 3), (0, 6), (9.6, 3)), 0xB46A0E, 1.7)
        shine(cv, (-6.4, 0), (-6.6, -6), (-2.6, -8.4), w=2.8, a=0.95)
        bow = union(smooth([(0, -11), (-9, -16), (-8, -7)]), smooth([(0, -11), (9, -16), (8, -7)]))
        shape(cv, bow, 0xF0483E, 1.6)
        dot(cv, 0, -11, 2.4, 0xC62E2A)

    return (-16, -20, 16, 18), draw


def magnet():
    def draw(cv):
        m = skia.Path()
        m.moveTo(-13, -12)
        m.lineTo(-13, 2)
        m.cubicTo(-13, 19, 13, 19, 13, 2)
        m.lineTo(13, -12)
        m.lineTo(5, -12)
        m.lineTo(5, 2)
        m.cubicTo(5, 8.5, -5, 8.5, -5, 2)
        m.lineTo(-5, -12)
        m.close()
        shape(cv, m, (0xFF6F5E, 0xD02F2C), 2.3)
        for s in (-1, 1):
            tip = poly([(s * 13, -12), (s * 5, -12), (s * 5, -5), (s * 13, -5)])
            shape(cv, tip, (0xFFFFFF, 0xCBD2E0), 2.0)
        shine(cv, (-9.5, -1), (-9.5, 9), (-2, 11), w=2.2)
        for x0, y0, x1, y1 in ((-12, -17, -14, -15), (0, -18, 0, -13), (12, -17, 14, -15)):
            line(cv, x0, y0, x1, y1, 1.8, 0xF5A11C)

    return (-18, -20, 18, 20), draw


def amulet():
    def draw(cv):
        stroke(cv, oval(0, -17, 3.4, 3.4), w=2.0)
        disc = oval(0, 0, 14.5, 14.5)
        shape(cv, disc, (0x8FE8D8, 0x1E9E9A), 2.4)
        s = skia.Path()
        s.moveTo(0, -9)
        s.lineTo(9, -5)
        s.cubicTo(8, 4, 4, 8, 0, 10)
        s.cubicTo(-4, 8, -8, 4, -9, -5)
        s.close()
        shape(cv, s, (0xFFFFFF, 0xC9F1EC), 1.8)
        dot(cv, 0, -0.5, 3.0, 0x1E9E9A)
        shine(cv, (-11, -2), (-10, -9), (-4, -11.5), w=2.2)
        dot(cv, 0, 17, 3.0, 0xF0483E)
        for x in (-4, 0, 4):
            line(cv, x * 0.4, 18, x, 26, 2.0, 0xE0433A)

    return (-18, -22, 18, 28), draw


def bowl():
    def draw(cv):
        b = skia.Path()
        b.moveTo(-18, -1)
        b.cubicTo(-17, 20, 17, 20, 18, -1)
        b.close()
        shape(cv, b, (0xFFFFFF, 0xCFDDF2), 2.3)
        stroke(cv, curve((-14, 7), (0, 12), (14, 7)), 0x3C7BC8, 2.6)
        soup = oval(0, -1, 18, 5.4)
        shape(cv, soup, 0xF9A63A, 2.1)
        shape(cv, oval(-5, -1.4, 4.4, 2.2), 0xFFE08A, 1.2)
        dot(cv, 6, -0.6, 1.8, 0x5DB548)
        for x in (-7, 3, 11):
            stroke(cv, curve((x, -6), (x - 3, -9), (x + 3, -11), (x, -14)), 0xFFFFFF, 2.2, 0.95)

    return (-22, -16, 22, 20), draw


# ---------------------------------------------------------------- 大牦牛

FUR = (0xA8754F, 0x5F3E2A)


def yak_body():
    def draw(cv):
        p = skia.Path()
        p.moveTo(-50, -34)
        p.cubicTo(-54, -58, -40, -70, -16, -70)
        p.cubicTo(2, -71, 6, -90, 24, -89)
        p.cubicTo(42, -87, 52, -66, 51, -44)
        p.cubicTo(51, -28, 44, -18, 38, -14)
        xs = [38, 27, 16, 5, -6, -17, -28, -39, -51]
        ys = [-14, -10, -9, -8, -8, -9, -11, -14, -34]
        for i in range(len(xs) - 1):
            x0, x1 = xs[i], xs[i + 1]
            if i < len(xs) - 2:
                p.quadTo((x0 + x1) / 2 + 1, max(ys[i], ys[i + 1]) + 11, x1, ys[i + 1])
            else:
                p.quadTo(x1 - 3, -12, x1 + 1, -34)
        p.close()
        fill(cv, p, FUR)
        clipped(cv, p, oval(0, -8, 62, 22), 0x35200F, 0.28)
        clipped(cv, p, oval(16, -86, 30, 14), 0xD7A477, 0.55)
        stroke(cv, p, w=2.8)
        for x, y in ((-44, -36), (-34, -26), (-14, -24), (6, -23), (26, -27), (40, -38), (36, -62), (-42, -52)):
            stroke(cv, curve((x, y), (x + 1, y + 8), (x + 6, y + 9)), 0x43291A, 1.8)
        cloth = smooth([(-31, -69), (-10, -75), (9, -72), (13, -47), (-12, -40), (-35, -47)])
        shape(cv, cloth, (0xFF6A55, 0xCF332F), 2.3)
        stroke(cv, curve((-33, -50), (-12, -42), (11, -50)), 0xFFD34D, 3.4)
        stroke(cv, curve((-28, -67), (-10, -71.5), (7, -69)), 0xFFD34D, 2.2)
        star = poly([(-11 + math.cos(-math.pi / 2 + i * math.pi / 5) * (8 if i % 2 == 0 else 3.6),
                      -57 + math.sin(-math.pi / 2 + i * math.pi / 5) * (8 if i % 2 == 0 else 3.6))
                     for i in range(10)])
        shape(cv, star, 0xFFD34D, 1.6)
        for x, y in ((-28, -42), (-19, -40), (-10, -38.5), (-1, -41), (7, -44)):
            line(cv, x, y, x - 0.5, y + 7, 2.6, 0xFFD34D)
            dot(cv, x, y + 8, 2.0, 0xF0483E)
        shine(cv, (-42, -56), (-36, -66), (-24, -67), w=3.0, a=0.55)

    return (-68, -98, 62, 14), draw


def yak_head():
    def draw(cv):
        def horn(pts, fillc):
            p = skia.Path()
            p.moveTo(*pts[0])
            p.cubicTo(*pts[1], *pts[2], *pts[3])
            p.cubicTo(*pts[4], *pts[5], *pts[6])
            p.close()
            shape(cv, p, fillc, 2.2)

        horn([(8, -9), (-6, -22), (-4, -40), (13, -42), (6, -34), (8, -22), (17, -13)], (0xE9DCC0, 0xBBA783))
        head = oval(16, 2, 20, 15.5, 18)
        shape(cv, head, FUR, 2.6)
        ear = smooth([(3, -7), (-8, -10), (-9, -2), (2, 2)])
        shape(cv, ear, FUR, 2.2)
        dot(cv, -3, -4, 2.6, 0xF09C9C, 0.9)
        horn([(16, -11), (7, -27), (17, -46), (37, -41), (27, -37), (20, -27), (25, -12)], (0xFFF6E0, 0xDDC99C))
        for x, y in ((14.5, -24), (17.5, -31)):
            stroke(cv, curve((x, y), (x + 4, y + 1), (x + 8, y - 1)), 0xA8926C, 1.5)
        muzzle = oval(29.5, 9, 12, 9.4, 12)
        shape(cv, muzzle, (0xF3D3B0, 0xD4A67E), 2.2)
        dot(cv, 36, 6.6, 1.9)
        dot(cv, 29, 5.6, 1.6)
        stroke(cv, curve((24, 13), (31, 17), (38, 12)), w=1.8)
        shape(cv, oval(20, -2.5, 5.2, 5), 0xFFFFFF, 1.8)
        eye(cv, 21.4, -2.2, 3.1)
        line(cv, 13, -9.5, 24, -10.5, 2.4)
        tuft = smooth([(3, -10), (10, -17), (15, -12), (22, -16), (25, -9), (19, -6), (15, -9), (10, -5)])
        shape(cv, tuft, (0x6A4228, 0x4A2C1A), 1.8)
        stroke(cv, curve((1, 10), (6, 18), (16, 20)), 0xF0483E, 3.6)
        shape(cv, oval(15, 23, 4.8, 4.8), (0xFFE665, 0xF5A11C), 1.8)
        line(cv, 11, 24.5, 19, 24.5, 1.3, 0x8A5A18)

    return (-12, -48, 48, 32), draw


def yak_leg():
    def draw(cv):
        leg = smooth([(-7, -3), (6, -3), (5.6, 10), (5, 20), (-4.6, 20), (-6, 10)])
        shape(cv, leg, FUR, 2.3)
        hoof = poly([(-5, 17), (5.4, 17), (7, 25), (-6, 25)])
        shape(cv, hoof, (0x55514A, 0x2F2C28), 2.0)
        line(cv, -3, 20, 2, 20, 1.2, 0xFFFFFF, 0.4)
        fur = skia.Path()
        fur.moveTo(-8, -3)
        fur.lineTo(7, -3)
        fur.lineTo(6.5, 6)
        scallop(fur, 6.5, 6, -7.5, 6, 3, 3.4)
        fur.close()
        fill(cv, fur, FUR)
        stroke(cv, curve((-7.5, 6), (-5, 11), (-2.8, 6)), w=1.5)

    return (-11, -7, 12, 30), draw


def yak_tail():
    def draw(cv):
        stroke(cv, curve((2, 0), (-12, -3), (-17, 9)), INK, 9.5)
        stroke(cv, curve((2, 0), (-12, -3), (-17, 9)), 0x8A5A3A, 6)
        tuft = smooth([(-18, 5), (-9, 15), (-10, 30), (-14, 26), (-17, 35), (-20, 27), (-25, 31), (-27, 17)])
        shape(cv, tuft, FUR, 2.2)

    return (-34, -12, 8, 38), draw


# ---------------------------------------------------------------- 雪团兔

WOOL = (0xFFFFFF, 0xD5E2F4)


def hare_body():
    def draw(cv):
        body = union(oval(-4, -30, 31, 19.5, -5), oval(-22, -28, 17, 17), oval(16, -34, 13.5, 14.5))
        shape(cv, body, WOOL, 2.6)
        stroke(cv, curve((-36, -21), (-25, -48), (-7, -27)), 0x9DAFD0, 2.0)
        for x, y in ((-24, -14), (-2, -12), (14, -17)):
            stroke(cv, curve((x, y), (x + 4, y + 3), (x + 8, y)), 0x9DAFD0, 1.6)
        shine(cv, (-30, -38), (-20, -47), (-6, -46), w=3.0)

    return (-48, -64, 36, 8), draw


def hare_head():
    def draw(cv):
        head = oval(10, -7, 18, 15.6, 6)
        shape(cv, head, WOOL, 2.6)
        eye(cv, 16.4, -10, 4.0)
        dot(cv, 27, -4.6, 2.6, 0xFF8FA3)
        stroke(cv, curve((27, -2), (25, 1.6), (21, 0)), w=1.5)
        stroke(cv, curve((27, -2), (28, 1.4), (30, 1)), w=1.5)
        dot(cv, 15, -0.5, 4.2, 0xFF9C9C, 0.55)
        for dy in (-3, 2):
            stroke(cv, curve((23, -2 + dy * 0.3), (31, -3 + dy), (39, -2 + dy * 2)), 0x6D7488, 1.1)
        band = smooth([(-7, 2), (4, 8), (19, 5), (20, 12), (5, 16), (-8, 9)])
        shape(cv, band, (0x5CC0EC, 0x2F86C2), 2.0)
        tail = poly([(-2, 9), (-13, 11), (-17, 20), (-9, 19), (-4, 16)])
        shape(cv, tail, (0x5CC0EC, 0x2F86C2), 2.0)

    return (-18, -30, 42, 22), draw


def hare_ear():
    def draw(cv):
        ear = oval(0, -20, 7.2, 22)
        shape(cv, ear, WOOL, 2.4)
        fill(cv, oval(0.8, -19, 3.2, 15), (0xFFB7C4, 0xFF8FA3))

    return (-11, -46, 11, 6), draw


def hare_fore():
    def draw(cv):
        arm = union(smooth([(-5, -3), (5, -3), (8, 12), (-1, 15)]), oval(6, 15, 6.6, 4.6))
        shape(cv, arm, WOOL, 2.3)
        for x in (5, 8.6):
            line(cv, x, 17, x + 0.6, 19, 1.3)

    return (-9, -8, 17, 24), draw


def hare_hind():
    def draw(cv):
        leg = union(oval(-2, 4, 11.5, 9.5, -28), smooth([(-10, 6), (-3, 13), (17, 14), (18, 21), (-4, 22), (-12, 14)]))
        shape(cv, leg, WOOL, 2.4)
        for x in (11, 14.6):
            line(cv, x, 17, x + 0.4, 21, 1.3)
        stroke(cv, curve((-8, -1), (6, -3), (7, 9)), 0x9DAFD0, 1.6)

    return (-18, -10, 26, 26), draw


def hare_tail():
    def draw(cv):
        t = union(*[oval(math.cos(i * 1.047) * 6, math.sin(i * 1.047) * 5.4, 6.4, 6.0) for i in range(6)])
        shape(cv, t, WOOL, 2.3)

    return (-16, -16, 16, 16), draw


# ---------------------------------------------------------------- 老铁锅与风筝


def wok_back():
    def draw(cv):
        inner = oval(0, -28, 52, 10.5)
        shape(cv, inner, (0x2A2C38, 0x565B70), 2.6)
        stroke(cv, curve((-40, -30), (0, -39), (40, -30)), 0x7C839C, 2.6)

    return (-60, -44, 60, -12), draw


def wok_front():
    def draw(cv):
        for k in (-1, 1):
            h = curve((k * 49, -30), (k * 68, -40), (k * 72, -20), (k * 48, -20))
            stroke(cv, h, INK, 9.5)
            stroke(cv, h, 0xC98A4E, 5.2)
        bowl_ = skia.Path()
        bowl_.moveTo(-53, -28)
        bowl_.cubicTo(-37, 8, 37, 8, 53, -28)
        bowl_.quadTo(0, -9, -53, -28)
        bowl_.close()
        shape(cv, bowl_, (0x7D8399, 0x343746), 2.8)
        rim = curve((-53, -28.4), (0, -9), (53, -28.4))
        stroke(cv, rim, INK, 6.6)
        stroke(cv, rim, 0xC3CADD, 3.4)
        shine(cv, (-40, -13), (-26, 0), (-4, -1.5), w=4.0, a=0.6)
        for x, y in ((14, -5), (28, -9)):
            shape(cv, oval(x, y, 3.4, 2.4), 0xC98A4E, 1.4)

    return (-66, -40, 66, 10), draw


def tassel():
    def draw(cv):
        t = smooth([(-2.6, 3), (2.6, 3), (7, 23), (3, 21), (0, 26), (-3, 21), (-7, 23)])
        shape(cv, t, (0xFF6A55, 0xD02F2C), 1.8)
        shape(cv, oval(0, 2, 3.8, 3.8), 0xF0483E, 1.7)
        line(cv, -3, 6, 3, 6, 2.4, 0xFFD34D)

    return (-9, -5, 9, 30), draw


def kite():
    def draw(cv):
        p = skia.Path()
        p.moveTo(0, -16)
        for c1x, c1y, c2x, c2y, x, y in (
                (24, -34, 62, -40, 86, -23), (60, -18, 44, -2, 30, 6), (36, 20, 40, 34, 38, 46),
                (24, 34, 10, 22, 0, 20), (-10, 22, -24, 34, -38, 46), (-40, 34, -36, 20, -30, 6),
                (-44, -2, -60, -18, -86, -23), (-62, -40, -24, -34, 0, -16)):
            p.cubicTo(c1x, c1y, c2x, c2y, x, y)
        p.close()
        fill(cv, p, (0xFFF8E6, 0xFFE6B8))
        for s in (-1, 1):
            clipped(cv, p, poly([(0, -18), (s * 26, -42), (s * 92, -30), (s * 62, -15), (s * 38, -8), (s * 14, -5)]),
                    0x4A86E8)
            clipped(cv, p, poly([(s * 58, -46), (s * 94, -30), (s * 70, -12), (s * 58, -20)]), 0xF0483E)
            clipped(cv, p, poly([(s * 14, 12), (s * 30, 14), (s * 46, 54), (s * 30, 44)]), 0xF0483E)
            stroke(cv, curve((s * 12, -10), (s * 40, -22), (s * 70, -27)), 0xFFD34D, 2.6)
            shape(cv, oval(s * 44, -17, 9.4, 9.4), (0xFF6A55, 0xD02F2C), 1.8)
            dot(cv, s * 44, -17, 3.6, 0xFFD34D)
        shape(cv, oval(0, 7, 10, 10), (0xFF8A75, 0xE8463E), 2.0)
        dot(cv, 0, 7, 3.4, 0xFFD34D)
        stroke(cv, p, w=2.8)
        shape(cv, oval(0, -18, 15, 14.6), (0x5A93F0, 0x3666C8), 2.6)
        for s in (-1, 1):
            shape(cv, oval(s * 6.2, -20.4, 5, 5.2), 0xFFFFFF, 1.6)
            eye(cv, s * 5.6, -20, 2.9)
        shape(cv, poly([(-4, -14), (4, -14), (0, -7)]), 0xFFD34D, 1.6)

    return (-98, -46, 98, 56), draw


# ---------------------------------------------------------------- 特效（白底描边，游戏里可着色）


def puff():
    def draw(cv):
        p = union(oval(0, -3, 17, 16), oval(-15, 6, 13, 12), oval(15, 5, 13, 12), oval(2, 9, 14, 12),
                  oval(-7, -11, 11, 11), oval(11, -9, 10, 10))
        shape(cv, p, SNOW, 2.6)
        shine(cv, (-20, 4), (-21, -4), (-12, -9), w=2.6)

    return (-32, -28, 32, 26), draw


def fleck():
    def draw(cv):
        s = poly([(math.cos(-math.pi / 2 + i * math.pi / 4) * (8 if i % 2 == 0 else 3.4),
                   math.sin(-math.pi / 2 + i * math.pi / 4) * (8 if i % 2 == 0 else 3.4)) for i in range(8)])
        shape(cv, s, 0xFFFFFF, 1.5)

    return (-10, -10, 10, 10), draw


def burst(kind):
    def draw(cv):
        r = random.Random(500 + kind)
        n = 9 + kind
        pts = []
        for i in range(n * 2):
            a = i * math.pi / n + r.uniform(-0.06, 0.06)
            rad = r.uniform(42, 56) if i % 2 == 0 else r.uniform(23, 30)
            pts.append((math.cos(a) * rad, math.sin(a) * rad))
        shape(cv, poly(pts), 0xFFFFFF, 3.2)
        for i in range(5):
            a = r.uniform(0, 6.283)
            x, y = math.cos(a) * r.uniform(55, 60), math.sin(a) * r.uniform(55, 60)
            shape(cv, oval(x, y, 3.4, 3.4), 0xFFFFFF, 2.0)

    return (-66, -66, 66, 66), draw


def ring():
    def draw(cv):
        c = oval(0, 0, 60, 60)
        for start, sweep in ((-80, 100), (40, 100), (160, 100)):
            a = skia.Path()
            a.addArc(skia.Rect(-60, -60, 60, 60), start, sweep)
            stroke(cv, a, INK, 11)
            stroke(cv, a, 0xFFFFFF, 6.4)

    return (-72, -72, 72, 72), draw


def star(kind):
    def draw(cv):
        s = poly([(math.cos(-math.pi / 2 + i * math.pi / 5 + kind * 0.3) * (34 if i % 2 == 0 else 15),
                   math.sin(-math.pi / 2 + i * math.pi / 5 + kind * 0.3) * (34 if i % 2 == 0 else 15))
                  for i in range(10)])
        shape(cv, s, (0xFFF07A, 0xFFC52E), 7)
        eye(cv, -7, -1, 4)
        eye(cv, 7, -1, 4)

    return (-42, -42, 42, 42), draw


def sprites():
    """名称 -> (坐标框, 画法, 每设计单位像素数)"""
    out = {}

    def add(name, spec, px=3.4):
        out[name] = (spec[0], spec[1], px)

    for i in range(4):
        add('pine%d' % i, pine(i), 2.6)
    for i in range(3):
        add('rock%d' % i, rock(i))
        add('snowman%d' % i, snowman(i), 3.0)
    add('stump', stump())
    add('cabin', cabin(), 2.8)
    add('door', door())
    add('window', window())
    add('lantern', lantern())
    add('bell', bell(), 4)
    add('magnet', magnet(), 4)
    add('amulet', amulet(), 4)
    add('bowl', bowl(), 4)
    for name, fn in (('yakBody', yak_body), ('yakHead', yak_head), ('yakLeg', yak_leg), ('yakTail', yak_tail),
                     ('hareBody', hare_body), ('hareHead', hare_head), ('hareEar', hare_ear), ('hareFore', hare_fore),
                     ('hareHind', hare_hind), ('hareTail', hare_tail), ('wokBack', wok_back),
                     ('wokFront', wok_front), ('tassel', tassel)):
        add(name, fn())
    add('kite', kite(), 3.0)
    add('puff', puff(), 3.0)
    add('fleck', fleck(), 4)
    for i in range(4):
        add('splat%d' % i, burst(i), 2.0)
    add('ring', ring(), 2.4)
    for i in range(2):
        add('star%d' % i, star(i), 2.0)
    return out


def render(box, draw, px):
    l, t, r, b = box
    w, h = int(math.ceil((r - l) * px)), int(math.ceil((b - t) * px))
    surf = skia.Surface(w, h)
    cv = surf.getCanvas()
    cv.clear(0)
    cv.scale(px, px)
    cv.translate(-l, -t)
    draw(cv)
    # 框按实际像素反算，避免取整带来的缩放误差
    return surf.makeImageSnapshot(), (l, t, w / px, h / px)
