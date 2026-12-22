package io.github.capsopasme.snowyhitch.app;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;

import java.util.LinkedHashMap;
import java.util.Map;

import io.github.capsopasme.snowyhitch.game.Gfx;
import io.github.capsopasme.snowyhitch.game.Shape;

/** Gfx 的 Canvas 实现。渐变按颜色缓存成单位大小，用局部矩阵拉伸，避免每帧新建。 */
final class CanvasGfx implements Gfx {
    private Canvas c;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shade = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix m = new Matrix();

    private static <V> LinkedHashMap<Long, V> lru(int cap) {
        return new LinkedHashMap<Long, V>(cap * 2, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<Long, V> e) {
                return size() > cap;
            }
        };
    }

    private final LinkedHashMap<Long, LinearGradient> linear = lru(96);
    private final LinkedHashMap<Long, RadialGradient> radial = lru(48);

    CanvasGfx() {
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeJoin(Paint.Join.ROUND);
    }

    void begin(Canvas canvas) {
        c = canvas;
    }

    @Override
    public void save() {
        c.save();
    }

    @Override
    public void restore() {
        c.restore();
    }

    @Override
    public void translate(float x, float y) {
        c.translate(x, y);
    }

    @Override
    public void scale(float x, float y) {
        c.scale(x, y);
    }

    @Override
    public void rotate(float degrees) {
        c.rotate(degrees);
    }

    @Override
    public void rect(float l, float t, float r, float b, int color) {
        fill.setColor(color);
        c.drawRect(l, t, r, b, fill);
    }

    private LinearGradient gradient(float y0, float y1, int c0, int c1) {
        long key = ((long) c0 << 32) | (c1 & 0xFFFFFFFFL);
        LinearGradient g = linear.get(key);
        if (g == null) {
            g = new LinearGradient(0, 0, 0, 1, c0, c1, Shader.TileMode.CLAMP);
            linear.put(key, g);
        }
        m.setScale(1, Math.max(1, y1 - y0));
        m.postTranslate(0, y0);
        g.setLocalMatrix(m);
        return g;
    }

    @Override
    public void vGradient(float l, float t, float r, float b, int top, int bottom) {
        shade.setShader(gradient(t, b, top, bottom));
        shade.setAlpha(255);
        c.drawRect(l, t, r, b, shade);
    }

    @Override
    public void circle(float x, float y, float r, int color) {
        fill.setColor(color);
        c.drawCircle(x, y, r, fill);
    }

    @Override
    public void oval(float l, float t, float r, float b, int color) {
        fill.setColor(color);
        c.drawOval(l, t, r, b, fill);
    }

    @Override
    public void roundRect(float l, float t, float r, float b, float radius, int color) {
        fill.setColor(color);
        c.drawRoundRect(l, t, r, b, radius, radius, fill);
    }

    @Override
    public void line(float x1, float y1, float x2, float y2, float width, int color) {
        stroke.setColor(color);
        stroke.setStrokeWidth(width);
        c.drawLine(x1, y1, x2, y2, stroke);
    }

    private static Path path(Shape s) {
        Path p = (Path) s.cache;
        if (p == null) {
            p = new Path();
            s.cache = p;
            s.changed = true;
        }
        if (s.changed) {
            p.rewind();
            float[] d = s.d;
            for (int i = 0; i < s.n; ) {
                float op = d[i++];
                if (op == Shape.MOVE) {
                    p.moveTo(d[i], d[i + 1]);
                    i += 2;
                } else if (op == Shape.LINE) {
                    p.lineTo(d[i], d[i + 1]);
                    i += 2;
                } else if (op == Shape.QUAD) {
                    p.quadTo(d[i], d[i + 1], d[i + 2], d[i + 3]);
                    i += 4;
                } else if (op == Shape.CUBIC) {
                    p.cubicTo(d[i], d[i + 1], d[i + 2], d[i + 3], d[i + 4], d[i + 5]);
                    i += 6;
                } else {
                    p.close();
                }
            }
            s.changed = false;
        }
        return p;
    }

    @Override
    public void fill(Shape s, int color) {
        fill.setColor(color);
        c.drawPath(path(s), fill);
    }

    @Override
    public void fillGradient(Shape s, float y0, float y1, int c0, int c1) {
        shade.setShader(gradient(y0, y1, c0, c1));
        shade.setAlpha(255);
        c.drawPath(path(s), shade);
    }

    @Override
    public void stroke(Shape s, float width, int color) {
        stroke.setColor(color);
        stroke.setStrokeWidth(width);
        c.drawPath(path(s), stroke);
    }

    @Override
    public void glow(float x, float y, float r, int color) {
        if (r <= 0) return;
        long key = color & 0xFFFFFF;
        RadialGradient g = radial.get(key);
        if (g == null) {
            int solid = 0xFF000000 | (color & 0xFFFFFF);
            g = new RadialGradient(0, 0, 1, solid, color & 0xFFFFFF, Shader.TileMode.CLAMP);
            radial.put(key, g);
        }
        m.setScale(r, r);
        m.postTranslate(x, y);
        g.setLocalMatrix(m);
        shade.setShader(g);
        shade.setAlpha(color >>> 24);
        c.drawCircle(x, y, r, shade);
    }

    private void font(float size, boolean bold) {
        text.setTextSize(size);
        text.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
    }

    @Override
    public void text(String s, float x, float y, float size, int color, int align, boolean bold) {
        font(size, bold);
        text.setColor(color);
        text.setTextAlign(align == CENTER ? Paint.Align.CENTER : align == RIGHT ? Paint.Align.RIGHT : Paint.Align.LEFT);
        c.drawText(s, x, y, text);
    }

    @Override
    public float textWidth(String s, float size, boolean bold) {
        font(size, bold);
        return text.measureText(s);
    }
}
