#!/usr/bin/env python3
"""重放 RecordGfx 录下的指令。用法: render.py frames.bin 输出目录 [缩放]  (需要 pip install skia-python numpy)"""
import os
import struct
import sys

import numpy as np
import skia

FONT_DIR = "/usr/share/fonts/opentype/noto/"
ART_DIR = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../../app/src/main/assets/art")


def load_face(bold):
    path = FONT_DIR + ("NotoSansCJK-Bold.ttc" if bold else "NotoSansCJK-Regular.ttc")
    for index in range(8):
        face = skia.Typeface.MakeFromFile(path, index)
        if face and face.getFamilyName().endswith("SC"):
            return face
    return skia.Typeface("sans", skia.FontStyle.Bold() if bold else skia.FontStyle.Normal())


class Reader:
    def __init__(self, data):
        self.d, self.p = data, 0

    def take(self, n):
        b = self.d[self.p:self.p + n]
        self.p += n
        return b

    def u8(self):
        return self.take(1)[0]

    def i32(self):
        return struct.unpack(">i", self.take(4))[0]

    def color(self):
        return struct.unpack(">I", self.take(4))[0]

    def f(self, n=1):
        v = struct.unpack(">%df" % n, self.take(4 * n))
        return v[0] if n == 1 else v

    def floats(self, n):
        return np.frombuffer(self.take(4 * n), ">f4").astype(np.float32)

    def text(self):
        return self.take(self.i32()).decode("utf-8")


def path_of(r):
    a = r.floats(r.i32())
    p = skia.Path()
    i = 0
    n = len(a)
    a = a.tolist()
    while i < n:
        c = a[i]
        i += 1
        if c == 0:
            p.moveTo(a[i], a[i + 1]); i += 2
        elif c == 1:
            p.lineTo(a[i], a[i + 1]); i += 2
        elif c == 2:
            p.quadTo(*a[i:i + 4]); i += 4
        elif c == 3:
            p.cubicTo(*a[i:i + 6]); i += 6
        else:
            p.close()
    return p


def main():
    src, outdir = sys.argv[1], sys.argv[2]
    scale = float(sys.argv[3]) if len(sys.argv) > 3 else 1.0
    os.makedirs(outdir, exist_ok=True)
    r = Reader(open(src, "rb").read())
    faces = [load_face(False), load_face(True)]
    linear = skia.SamplingOptions(skia.FilterMode.kLinear, skia.MipmapMode.kLinear)
    effects, images, shaders = {}, {}, {}
    W, H = r.i32(), 720
    surface = skia.Surface(int(W * scale), int(H * scale))
    canvas = surface.getCanvas()
    canvas.scale(scale, scale)

    def paint(c, **kw):
        return skia.Paint(Color=c, AntiAlias=True, **kw)

    while r.p < len(r.d):
        op = r.u8()
        if op == 0:
            name = r.text()
            surface.makeImageSnapshot().save(os.path.join(outdir, name + ".png"), skia.kPNG)
            canvas.restoreToCount(1)
            canvas.resetMatrix()
            canvas.scale(scale, scale)
        elif op == 1:
            canvas.save()
        elif op == 2:
            canvas.restore()
        elif op == 3:
            canvas.translate(*r.f(2))
        elif op == 4:
            canvas.scale(*r.f(2))
        elif op == 5:
            canvas.rotate(r.f())
        elif op == 6:
            canvas.skew(0, r.f())
        elif op == 7:
            l, t, rr, b = r.f(4)
            canvas.drawRect(skia.Rect(l, t, rr, b), paint(r.color()))
        elif op == 8:
            x, y, rad = r.f(3)
            c = r.color()
            canvas.drawCircle(x, y, rad, paint(c))
        elif op == 9:
            x1, y1, x2, y2, w = r.f(5)
            p = paint(r.color(), Style=skia.Paint.kStroke_Style, StrokeWidth=w)
            p.setStrokeCap(skia.Paint.kRound_Cap)
            canvas.drawLine(x1, y1, x2, y2, p)
        elif op == 10:
            path = path_of(r)
            canvas.drawPath(path, paint(r.color()))
        elif op == 11:
            path = path_of(r)
            w = r.f()
            p = paint(r.color(), Style=skia.Paint.kStroke_Style, StrokeWidth=w)
            p.setStrokeCap(skia.Paint.kRound_Cap)
            p.setStrokeJoin(skia.Paint.kRound_Join)
            canvas.drawPath(path, p)
        elif op == 12:
            tid = r.i32()
            l, t, rr, b = r.f(4)
            c = r.color()
            img, mono = images[tid]
            p = skia.Paint(AntiAlias=True)
            if mono:
                p.setColor(c)
            elif c != 0xFFFFFFFF:
                p.setColorFilter(skia.ColorFilters.Blend(c, skia.BlendMode.kModulate))
            canvas.drawImageRect(img, skia.Rect(l, t, rr, b), linear, p)
        elif op == 13:
            n = r.i32()
            xy = r.floats(n * 2).reshape(-1, 2).tolist()
            cols = np.frombuffer(r.take(4 * n), ">u4").tolist()
            if n >= 3:
                v = skia.Vertices(skia.Vertices.VertexMode.kTriangleStrip_VertexMode,
                                  [skia.Point(x, y) for x, y in xy], None, cols)
                canvas.drawVertices(v, skia.Paint(), skia.BlendMode.kDst)
        elif op == 14:
            sid = r.u8()
            path = path_of(r) if r.u8() else None
            l, t, rr, b = r.f(4)
            u = r.floats(24)
            tid = r.i32()
            if tid not in shaders:
                shaders[tid] = images[tid][0].makeShader(skia.TileMode.kRepeat, skia.TileMode.kRepeat,
                                                         skia.SamplingOptions(skia.FilterMode.kLinear))
            fid = r.i32()
            kids = [shaders[tid]]
            if fid >= 0:
                kids.append(images[fid][0].makeShader(skia.TileMode.kClamp, skia.TileMode.kClamp,
                                                      skia.SamplingOptions(skia.FilterMode.kLinear)))
            data = skia.Data.MakeWithCopy(u.tobytes())
            if len(kids) == 1:
                sh = effects[sid].makeShader(data, kids[0], 1)
            else:  # span 只是指针，vector 要留着引用
                hold = skia.VectorRuntimeEffectChildPtr([skia.RuntimeEffectChildPtr(k) for k in kids])
                sh = effects[sid].makeShader(data, skia.SpanRuntimeEffectChildPtr(hold))
            p = skia.Paint(AntiAlias=True, Shader=sh)
            if path is None:
                canvas.drawRect(skia.Rect(l, t, rr, b), p)
            else:
                canvas.drawPath(path, p)
        elif op == 15:
            path = path_of(r)
            y0, y1 = r.f(2)
            c0, c1 = r.color(), r.color()
            p = skia.Paint(AntiAlias=True, Shader=skia.GradientShader.MakeLinear(
                [skia.Point(0, y0), skia.Point(0, y1)], [c0, c1]))
            canvas.drawPath(path, p)
        elif op == 17:
            s = r.text()
            x, y, size = r.f(3)
            c0, c1, edge = r.color(), r.color(), r.color()
            width = r.f()
            align = r.u8()
            font = skia.Font(faces[1], size)
            adv = font.measureText(s)
            x -= adv / 2 if align == 1 else adv if align == 2 else 0
            p = paint(edge, Style=skia.Paint.kStroke_Style, StrokeWidth=width)
            p.setStrokeJoin(skia.Paint.kRound_Join)
            canvas.drawString(s, x, y, font, p)
            p = skia.Paint(AntiAlias=True, Shader=skia.GradientShader.MakeLinear(
                [skia.Point(0, y - size * 0.86), skia.Point(0, y + size * 0.08)], [c0, c1]))
            canvas.drawString(s, x, y, font, p)
        elif op == 16:
            s = r.text()
            x, y, size = r.f(3)
            c = r.color()
            align, bold = r.u8(), r.u8()
            font = skia.Font(faces[bold], size)
            font.setSubpixel(True)
            width = font.measureText(s)
            x -= width / 2 if align == 1 else width if align == 2 else 0
            canvas.drawString(s, x, y, font, paint(c))
        elif op == 18:
            tid, w, h = r.i32(), r.i32(), r.i32()
            mono = r.u8()
            if mono:
                a = np.frombuffer(r.take(w * h), np.uint8).reshape(h, w)
                img = skia.Image.fromarray(a.copy(), colorType=skia.kAlpha_8_ColorType)
            else:
                a = np.frombuffer(r.take(w * h * 4), np.uint8).reshape(h, w, 4)
                rgba = np.ascontiguousarray(a[..., [1, 2, 3, 0]])
                img = skia.Image.fromarray(rgba, colorType=skia.kRGBA_8888_ColorType, alphaType=skia.kUnpremul_AlphaType)
            images[tid] = (img.withDefaultMipmaps(), mono)
            shaders.pop(tid, None)
        elif op == 20:
            tid = r.i32()
            img = skia.Image.open(os.path.join(ART_DIR, r.text() + ".webp"))
            images[tid] = (img.withDefaultMipmaps(), 0)
        elif op == 21:
            tid, nx, ny = r.i32(), r.i32(), r.i32()
            xy = r.floats((nx + 1) * (ny + 1) * 2).reshape(ny + 1, nx + 1, 2)
            c = r.color()
            img = images[tid][0]
            pos, tex = [], []
            for j in range(ny):
                for i in range(nx):
                    for di, dj in ((0, 0), (1, 0), (0, 1), (1, 0), (1, 1), (0, 1)):
                        pos.append(skia.Point(float(xy[j + dj, i + di, 0]), float(xy[j + dj, i + di, 1])))
                        tex.append(skia.Point(img.width() * (i + di) / nx, img.height() * (j + dj) / ny))
            v = skia.Vertices(skia.Vertices.VertexMode.kTriangles_VertexMode, pos, tex)
            p = skia.Paint(AntiAlias=True, Shader=img.makeShader(skia.TileMode.kClamp, skia.TileMode.kClamp, linear))
            p.setAlphaf((c >> 24) / 255.0)
            if c & 0xFFFFFF != 0xFFFFFF:
                p.setColorFilter(skia.ColorFilters.Blend(c | 0xFF000000, skia.BlendMode.kModulate))
            canvas.drawVertices(v, p)
        elif op == 19:
            sid = r.u8()
            effects[sid] = skia.RuntimeEffect.MakeForShader(r.text())
            if effects[sid] is None:
                raise SystemExit("着色器 %d 编译失败" % sid)
        else:
            raise SystemExit("未知指令 %d @%d" % (op, r.p))


if __name__ == "__main__":
    main()
