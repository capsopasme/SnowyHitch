"""把主角原画拆成可以动的零件。

原画（tools/art/hero_src/，由用户提供的立绘抠图而来）只有完整姿势，这里按多边形切出
头盔、立领、躯干、手臂、披风、飘带；原画里腿都化在雾里，跑起来需要完整的腿，按同一套
配色画出来。游戏里由 HeroRig 用骨骼和布料把它们连续地驱动起来。

每个零件的坐标以关节为原点，单位是游戏里的设计单位。带 _e 的是发光层（白色，运行时着色）。
"""
import os

import cv2
import numpy as np
import skia

HERE = os.path.dirname(os.path.abspath(__file__))
SRC = os.path.join(HERE, 'hero_src')

T_UNIT = 0.250   # title.webp 1 像素 = 多少设计单位
H_UNIT = 0.330   # 头盔和立领放大一些，小尺寸下更好认
P_UNIT = 0.300   # 其余姿势图


def load(name):
    return cv2.imread(os.path.join(SRC, name + '.webp'), cv2.IMREAD_UNCHANGED)


def mask(shape, poly, feather):
    s = 4
    m = np.zeros((shape[0] * s, shape[1] * s), np.uint8)
    cv2.fillPoly(m, [np.round(np.array(poly, np.float32) * s).astype(np.int32)], 255)
    m = cv2.resize(m, (shape[1], shape[0]), interpolation=cv2.INTER_AREA)
    if feather > 0:
        m = cv2.GaussianBlur(m, (0, 0), feather)
    return m.astype(np.float32) / 255


def under(img, poly, color, feather=1.2):
    """在 poly 里垫一层深色，补上被别的零件挡住的地方。"""
    m = mask(img.shape, poly, feather)[..., None]
    a = img[..., 3:].astype(np.float32) / 255
    out_a = a + m * (1 - a)
    rgb = (img[..., :3] * a + np.array(color[::-1], np.float32) * m * (1 - a)) / np.maximum(out_a, 1e-3)
    return np.dstack([rgb, out_a * 255]).clip(0, 255).round().astype(np.uint8)


def cut(img, poly, feather=0.8):
    o = img.astype(np.float32)
    o[..., 3] *= mask(img.shape, poly, feather)
    return o.round().astype(np.uint8)


def finish(img, pivot, unit, pad=3):
    """裁边，返回 (图, 坐标框)。"""
    img = cv2.copyMakeBorder(img, 8, 8, 8, 8, cv2.BORDER_CONSTANT, value=(0, 0, 0, 0))
    ys, xs = np.nonzero(img[..., 3] > 2)
    x0, x1 = max(0, xs.min() - pad), min(img.shape[1], xs.max() + pad + 1)
    y0, y1 = max(0, ys.min() - pad), min(img.shape[0], ys.max() + pad + 1)
    # 透明像素也带上附近的颜色，缩放时边缘不发白
    c = img[y0:y1, x0:x1].copy()
    c = bleed(c)
    return c, [(x0 - 8 - pivot[0]) * unit, (y0 - 8 - pivot[1]) * unit, (x1 - x0) * unit, (y1 - y0) * unit]


def bleed(img):
    a = img[..., 3:].astype(np.float32) / 255
    pre = img[..., :3].astype(np.float32) * a
    k = (0, 0)
    num, den = cv2.GaussianBlur(pre, k, 3), cv2.GaussianBlur(a, k, 3)
    fill = num / np.maximum(den[..., None], 1e-4)
    out = img.copy()
    low = a[..., 0] < 0.02
    out[low, :3] = fill[low].clip(0, 255)
    return out


def emissive(img, lo=88, hi=205):
    """亮紫色的棱线和内衬单独成一层，呼吸时一起明暗。"""
    f = img[..., :3].astype(np.float32)
    b, g, r = f[..., 0], f[..., 1], f[..., 2]
    v = b * 0.55 + r * 0.45
    sat = np.clip((v - g) / 60, 0, 1)
    e = np.clip((v - lo) / (hi - lo), 0, 1) * sat * (img[..., 3] / 255.0)
    out = np.full_like(img, 255)
    out[..., 3] = (cv2.GaussianBlur(e, (0, 0), 0.7) * 255).clip(0, 255).round().astype(np.uint8)
    return out


# ---------------------------------------------------------------- 画出来的腿

PX = 5.0


def col(rgb, a=1.0):
    return skia.ColorSetARGB(int(a * 255), rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255)


def paint_part(box, draw, grain):
    """画完轮廓和明暗后，叠一层从原画躯干铠甲取来的笔触，质感才和其余零件一致。"""
    l, t, r, b = box
    ss = 2
    w, h = int(round((r - l) * PX)), int(round((b - t) * PX))
    surf = skia.Surface.MakeRasterN32Premul(w * ss, h * ss)
    cv = surf.getCanvas()
    cv.scale(PX * ss, PX * ss)
    cv.translate(-l, -t)
    draw(cv)
    arr = surf.makeImageSnapshot().toarray(colorType=skia.kBGRA_8888_ColorType, alphaType=skia.kUnpremul_AlphaType)
    out = cv2.resize(arr, (w, h), interpolation=cv2.INTER_AREA).astype(np.float32)
    g = cv2.resize(grain, (w, h), interpolation=cv2.INTER_CUBIC).astype(np.float32)
    low = cv2.GaussianBlur(g, (0, 0), 9)
    detail = (g - low) * 1.05
    lum = out[..., :3].max(axis=2, keepdims=True) / 255
    out[..., :3] = np.clip(out[..., :3] * 0.94 + detail * (1 - 0.65 * lum), 0, 255)
    return bleed(np.ascontiguousarray(out.round().astype(np.uint8))), [l, t, w / PX, h / PX]


def curve(pts, close=True):
    """第一项是起点，其余每项 2 个数是直线、6 个数是三次曲线。"""
    p = skia.Path()
    p.moveTo(*pts[0])
    for q in pts[1:]:
        if len(q) == 2:
            p.lineTo(*q)
        else:
            p.cubicTo(*q)
    if close:
        p.close()
    return p


def body(cv, path, top, low, g0, g1):
    cv.drawPath(path, skia.Paint(AntiAlias=True, Shader=skia.GradientShader.MakeLinear(
        [skia.Point(*g0), skia.Point(*g1)], [col(top), col(low)])))


def blade(cv, p0, c1, c2, p1, w, rgb, a=1.0, glow=0.0):
    """两头尖、中间鼓的一笔高光，像原画里棱线的画法。"""
    n = 18
    left, right = [], []
    for i in range(n + 1):
        t = i / n
        u = 1 - t
        x = u ** 3 * p0[0] + 3 * u * u * t * c1[0] + 3 * u * t * t * c2[0] + t ** 3 * p1[0]
        y = u ** 3 * p0[1] + 3 * u * u * t * c1[1] + 3 * u * t * t * c2[1] + t ** 3 * p1[1]
        dx = 3 * u * u * (c1[0] - p0[0]) + 6 * u * t * (c2[0] - c1[0]) + 3 * t * t * (p1[0] - c2[0])
        dy = 3 * u * u * (c1[1] - p0[1]) + 6 * u * t * (c2[1] - c1[1]) + 3 * t * t * (p1[1] - c2[1])
        d = max(1e-3, (dx * dx + dy * dy) ** 0.5)
        k = w * 0.5 * np.sin(np.pi * min(1, t * 0.92 + 0.04)) ** 0.8
        left.append((x - dy / d * k, y + dx / d * k))
        right.append((x + dy / d * k, y - dx / d * k))
    p = skia.Path()
    p.moveTo(*left[0])
    for q in left[1:] + right[::-1]:
        p.lineTo(*q)
    p.close()
    if glow:
        cv.drawPath(p, skia.Paint(AntiAlias=True, Color=col(rgb, a * 0.55),
                                  MaskFilter=skia.MaskFilter.MakeBlur(skia.kNormal_BlurStyle, glow)))
    cv.drawPath(p, skia.Paint(AntiAlias=True, Color=col(rgb, a)))


def tatter(cv, pts, a=1.0):
    """烟一样的碎布梢：根部深、梢头淡紫半透明。"""
    p = curve(pts)
    b = p.getBounds()
    cv.drawPath(p, skia.Paint(AntiAlias=True, Shader=skia.GradientShader.MakeLinear(
        [skia.Point(b.right(), b.centerY()), skia.Point(b.left(), b.centerY())],
        [col(0x1D1433, a), col(0x4A3488, a), col(0x8D6FDC, a * 0.55)], [0, 0.55, 1])))


INKY, DARK, MID, LIT = 0x0B0815, 0x140E22, 0x231A3E, 0x372A66
EDGE, HOT = 0x5B3FA8, 0xA98CF5


def thigh(cv):
    p = curve([(-7.0, -5), (-9.0, 2, -7.6, 13, -4.4, 25), (-2.6, 28.0, 3.0, 28.2, 4.6, 24.8),
               (7.0, 16, 8.6, 6, 7.0, -5), (3, -8.6, -4, -8.6, -7.0, -5)])
    body(cv, p, INKY, DARK, (-6, 0), (6, 8))
    plate = curve([(1.2, -5), (4.6, -5, 7.0, -3.4, 7.2, 0), (7.8, 8, 6.2, 17, 4.4, 24), (2.4, 17, 0.0, 8, 1.2, -5)])
    body(cv, plate, LIT, DARK, (8, -2), (0, 16))
    lap = curve([(-7.4, 4), (-2, 7.6, 3, 8.4, 7.8, 6.4), (7.4, 9.6, 7.0, 12, 6.4, 14.2), (1, 13.2, -4, 10.8, -7.8, 8)])
    body(cv, lap, MID, INKY, (6, 6), (-4, 13))
    blade(cv, (7.0, -4), (8.6, 6), (7.0, 16), (4.8, 25), 1.0, HOT, 0.95, 0.7)
    blade(cv, (1.0, -4), (0.2, 7), (2.4, 16), (4.2, 24), 0.7, EDGE, 0.9)
    blade(cv, (-7.6, 7.8), (-3, 10.9), (1, 13.2), (6.6, 14.1), 0.75, EDGE, 0.95)
    blade(cv, (-3.4, 14), (-3.8, 18), (-3.0, 22), (-1.8, 25), 0.6, EDGE, 0.55)
    blade(cv, (2.8, 15), (3.6, 18), (4.0, 20), (4.2, 23), 0.5, HOT, 0.5)


def shin(cv):
    tatter(cv, [(-3.6, 5), (-8, 7, -10, 10, -15.5, 10.5), (-12, 13.4, -8, 14.4, -4.2, 12)], 0.9)
    tatter(cv, [(-3.8, 11), (-7, 14.6, -9, 18, -13.5, 20), (-9, 21.4, -5.4, 20.6, -2.8, 18)], 0.85)
    p = curve([(-4.6, -1), (-6.6, 4, -5.6, 11, -2.6, 25), (-1.4, 27, 1.4, 27, 2.4, 25),
               (3.6, 15, 4.8, 8, 4.4, -1), (2, -4.4, -3, -4.4, -4.6, -1)])
    body(cv, p, INKY, DARK, (-5, 0), (4, 12))
    greave = curve([(-0.4, 1), (2.8, -1, 5.0, 1, 4.8, 6), (4.4, 13, 3.4, 20, 2.4, 25.4), (0.8, 18, -1.6, 10, -0.4, 1)])
    body(cv, greave, LIT, INKY, (6, 1), (-1, 18))
    blade(cv, (4.6, 3), (5.2, 11), (3.8, 19), (2.6, 25.4), 1.0, HOT, 1.0, 0.7)
    blade(cv, (-0.4, 2), (-1.4, 10), (0.6, 18), (2.2, 25), 0.65, EDGE, 0.9)
    blade(cv, (-5.4, 4), (-5.6, 10), (-4.2, 16), (-2.8, 22), 0.6, EDGE, 0.5)
    blade(cv, (0.4, 9), (1.8, 10.4), (3.0, 10.4), (4.6, 9), 0.6, EDGE, 0.9)
    knee = curve([(-2.8, -4.4), (0.6, -6.6, 3.8, -6.0, 5.2, -3.2), (7.0, -4.2, 8.4, -6.0, 9.4, -8.6), (9.4, -3.4, 7.4, 1.6, 4.4, 4.6),
                  (1.0, 4.2, -2.2, 1.4, -2.8, -4.4)])
    body(cv, knee, LIT, INKY, (8, -7), (-1, 4))
    blade(cv, (5.0, -3.4), (7.0, -4.0), (8.2, -5.8), (9.4, -8.6), 0.8, HOT, 1.0, 0.6)
    blade(cv, (-2.6, -4.4), (0.6, -6.4), (3.4, -5.8), (5.0, -3.4), 0.65, EDGE, 0.95)
    blade(cv, (9.2, -7), (8.8, -2.4), (7.0, 1.8), (4.4, 4.4), 0.7, EDGE, 0.95)


def foot(cv):
    p = curve([(-3.0, -2.6), (-4.2, 0.4, -5.2, 3, -6.2, 5.5), (-2, 6.2, 6, 6.2, 12.8, 5.4),
               (9.8, 3.0, 6.0, 1.2, 3.0, -2.6), (1.4, -4.2, -2, -4.2, -3.0, -2.6)])
    body(cv, p, MID, INKY, (6, -1), (-3, 6))
    blade(cv, (2.8, -2.6), (5.8, 1.2), (9.4, 3.0), (12.8, 5.3), 0.9, HOT, 1.0, 0.6)
    blade(cv, (-2.0, -1), (0.4, 2.4), (4, 4.0), (8.2, 4.8), 0.6, EDGE, 0.85)
    blade(cv, (-6.0, 5.4), (-1, 6.0), (5, 6.0), (12.0, 5.5), 0.5, EDGE, 0.7)


# ---------------------------------------------------------------- 汇总

def build():
    """返回 {名字: (BGRA 图, 坐标框)}"""
    t, idle, jump = load('title'), load('idle'), load('jump')
    out = {}

    helm = cut(t, [(412, -4), (432, -4), (470, 16), (497, 50), (488, 14), (500, 12), (520, 40), (531, 76), (526, 88),
                   (518, 84), (515, 92), (511, 97), (500, 95), (490, 93), (479, 86), (470, 76), (463, 64), (454, 50),
                   (462, 44), (462, 36), (446, 20)], 0.6)
    out['hp_helm'] = finish(helm, (486, 92), H_UNIT)

    collar = under(t, [(438, 60), (470, 60), (500, 78), (512, 98), (500, 126), (470, 120), (446, 96)], (0x17, 0x10, 0x2A))
    collar = cut(collar, [(390, 18), (408, 20), (402, 45), (410, 56), (430, 49), (455, 52), (474, 70), (488, 86),
                          (500, 93), (522, 98), (512, 125), (514, 136), (500, 140), (486, 134), (470, 126), (458, 112),
                          (438, 100), (420, 92), (440, 86), (425, 68), (393, 64)], 0.7)
    out['hp_collar'] = finish(collar, (486, 122), H_UNIT)

    torso = under(jump, [(236, 96), (276, 92), (300, 122), (296, 150), (268, 184), (242, 194), (226, 180), (216, 140)],
                  (0x14, 0x0E, 0x26), 2)
    torso = cut(torso, [(232, 84), (262, 80), (285, 96), (296, 108), (306, 128), (308, 138), (298, 150), (285, 172),
                        (268, 188), (250, 197), (236, 197), (222, 188), (212, 164), (210, 132), (216, 106)], 1.4)
    out['hp_torso'] = finish(torso, (240, 190), P_UNIT)

    arm = cut(idle, [(302, 142), (311, 130), (322, 137), (340, 160), (352, 180), (362, 200), (366, 225), (364, 255),
                     (338, 250), (332, 215), (316, 200), (308, 170)], 0.8)
    out['hp_arm'] = finish(arm, (313, 146), 0.35)

    cape = cut(t, [(-5, 120), (80, 115), (190, 140), (300, 185), (360, 172), (418, 126), (440, 110), (466, 118),
                   (484, 132), (474, 156), (436, 215), (385, 268), (340, 305), (304, 345), (300, 395), (270, 395),
                   (250, 362), (180, 335), (140, 430), (60, 430), (-5, 320)], 2.2)
    out['hp_cape'] = finish(cape, (468, 124), T_UNIT)

    # 腰间的碎布：取立绘下摆
    robe = cut(t, [(372, 326), (420, 314), (490, 324), (522, 330), (530, 420), (505, 470), (440, 505), (340, 470),
                   (296, 420), (300, 350)], 2.4)
    out['hp_robe'] = finish(robe, (505, 322), T_UNIT)

    # 躯干铠甲里最平整的一块，当作腿甲的笔触来源
    armor = under(jump, [(200, 84), (312, 84), (312, 200), (200, 200)], (0x14, 0x0E, 0x26), 0)[112:182, 222:284, :3]
    out['hp_thigh'] = paint_part((-12, -11, 12, 31), thigh, armor)
    out['hp_shin'] = paint_part((-18, -11, 12, 30), shin, armor[::-1])
    out['hp_foot'] = paint_part((-9, -6, 15, 9), foot, armor[10:40])
    for n in ('hp_helm', 'hp_collar', 'hp_torso', 'hp_arm', 'hp_cape', 'hp_robe', 'hp_thigh', 'hp_shin', 'hp_foot'):
        out[n + '_e'] = (emissive(out[n][0]), out[n][1])
    return out


if __name__ == '__main__':
    import sys
    parts = build()
    W = np.full((1000, 1500, 3), (215, 232, 235), np.uint8)
    x = y = 10
    row = 0
    for n, (img, box) in parts.items():
        if n.endswith('_e'):
            continue
        s = 3.2 * box[2] / img.shape[1]
        c = cv2.resize(img, None, fx=s, fy=s, interpolation=cv2.INTER_AREA)
        h, w = c.shape[:2]
        if x + w > 1490:
            x, y, row = 10, y + row + 30, 0
        a = c[..., 3:] / 255.0
        W[y:y + h, x:x + w] = (W[y:y + h, x:x + w] * (1 - a) + c[..., :3] * a).astype(np.uint8)
        cv2.circle(W, (int(x - box[0] * 3.2), int(y - box[1] * 3.2)), 3, (0, 0, 255), -1)
        cv2.putText(W, n, (x, y + h + 18), 0, 0.6, (0, 0, 200), 1)
        print(n, img.shape, [round(v, 1) for v in box])
        x += w + 20
        row = max(row, h)
    cv2.imwrite(sys.argv[1], W)
