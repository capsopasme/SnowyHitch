package io.github.capsopasme.snowyhitch.app;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.BlendMode;
import android.graphics.BlendModeColorFilter;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.RuntimeShader;
import android.graphics.Shader;
import android.graphics.Typeface;

import java.nio.ByteBuffer;
import java.util.LinkedHashMap;
import java.util.Map;

import io.github.capsopasme.snowyhitch.game.Gfx;
import io.github.capsopasme.snowyhitch.game.Shaders;
import io.github.capsopasme.snowyhitch.game.Shape;
import io.github.capsopasme.snowyhitch.game.Tex;

/** Gfx 的 Canvas 实现：贴图用正片叠底上色，死气用 AGSL（RuntimeShader），文字用系统字体。 */
final class CanvasGfx implements Gfx {
    private Canvas c;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint image = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint mesh = new Paint();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Paint grad = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Paint logo = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final RectF dst = new RectF();
    private final Typeface regular = Typeface.DEFAULT, bold = Typeface.create(Typeface.DEFAULT, Typeface.BOLD),
            black = Typeface.create(Typeface.DEFAULT, 900, false);

    private final RuntimeShader[] effects = new RuntimeShader[Shaders.COUNT];
    private final Tex[] effectNoise = new Tex[Shaders.COUNT];
    private float[] meshXy = new float[0];
    private int[] meshColors = new int[0];

    private final LinkedHashMap<Integer, BlendModeColorFilter> filters =
            new LinkedHashMap<Integer, BlendModeColorFilter>(128, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<Integer, BlendModeColorFilter> e) {
                    return size() > 96;
                }
            };

    private final LinkedHashMap<Long, LinearGradient> grads = new LinkedHashMap<Long, LinearGradient>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, LinearGradient> e) {
            return size() > 48;
        }
    };

    CanvasGfx() {
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeJoin(Paint.Join.ROUND);
        mesh.setColor(0xFFFFFFFF);
        logo.setTypeface(black);
        logo.setStrokeJoin(Paint.Join.ROUND);
        // 启动时就编译，写错了立刻暴露
        for (int i = 0; i < Shaders.COUNT; i++) effects[i] = new RuntimeShader(Shaders.SRC[i]);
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
    public void skew(float ky) {
        c.skew(0, ky);
    }

    @Override
    public void rect(float l, float t, float r, float b, int color) {
        fill.setColor(color);
        c.drawRect(l, t, r, b, fill);
    }

    @Override
    public void circle(float x, float y, float r, int color) {
        fill.setColor(color);
        c.drawCircle(x, y, r, fill);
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
    public void stroke(Shape s, float width, int color) {
        stroke.setColor(color);
        stroke.setStrokeWidth(width);
        c.drawPath(path(s), stroke);
    }

    private static Bitmap bitmap(Tex t) {
        Bitmap b = (Bitmap) t.cache;
        if (b != null) return b;
        if (t.alpha != null) {
            b = Bitmap.createBitmap(t.w, t.h, Bitmap.Config.ALPHA_8);
            int row = b.getRowBytes();
            byte[] data = t.alpha;
            if (row != t.w) {
                data = new byte[row * t.h];
                for (int y = 0; y < t.h; y++) System.arraycopy(t.alpha, y * t.w, data, y * row, t.w);
            }
            b.copyPixelsFromBuffer(ByteBuffer.wrap(data));
        } else {
            b = Bitmap.createBitmap(t.argb, t.w, t.h, Bitmap.Config.ARGB_8888);
        }
        b.setHasMipMap(true);
        b.prepareToDraw();
        t.cache = b;
        return b;
    }

    /** 颜色滤镜只按 RGB 缓存，透明度走画笔：呼吸的明暗每帧都在变，不能每帧新建滤镜 */
    private void tint(Tex t, int color) {
        if (t.alpha != null) {
            image.setColorFilter(null);
            image.setColor(color);
            return;
        }
        image.setColor(color | 0xFFFFFF);
        int rgb = color | 0xFF000000;
        if (rgb == 0xFFFFFFFF) {
            image.setColorFilter(null);
            return;
        }
        BlendModeColorFilter f = filters.get(rgb);
        if (f == null) {
            f = new BlendModeColorFilter(rgb, BlendMode.MODULATE);
            filters.put(rgb, f);
        }
        image.setColorFilter(f);
    }

    @Override
    public void tex(Tex t, float l, float top, float r, float b, int color) {
        if (color >>> 24 == 0) return;
        Bitmap bmp = bitmap(t);
        tint(t, color);
        dst.set(l, top, r, b);
        c.drawBitmap(bmp, null, dst, image);
    }

    @Override
    public void mesh(Tex t, int nx, int ny, float[] xy, int color) {
        if (color >>> 24 == 0) return;
        Bitmap bmp = bitmap(t);
        tint(t, color);
        c.drawBitmapMesh(bmp, nx, ny, xy, 0, null, 0, image);
    }

    @Override
    public void strip(float[] xy, int[] colors, int n) {
        if (n < 3) return;
        // drawVertices 按坐标个数（n*2）检查两个数组的长度
        int len = n * 2;
        if (meshColors.length < len) {
            meshColors = new int[len * 2];
            meshXy = new float[len * 2];
        }
        System.arraycopy(xy, 0, meshXy, 0, len);
        System.arraycopy(colors, 0, meshColors, 0, n);
        c.drawVertices(Canvas.VertexMode.TRIANGLE_STRIP, len, meshXy, 0, null, 0, meshColors, 0,
                null, 0, 0, mesh);
    }

    private static BitmapShader tiled(Tex t) {
        BitmapShader s = new BitmapShader(bitmap(t), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
        s.setFilterMode(BitmapShader.FILTER_MODE_LINEAR);
        return s;
    }

    /** 每帧改写的数据贴图：三张位图轮换，免得改到渲染线程正在上传的那张 */
    private static final class Field {
        final Bitmap[] ring = new Bitmap[3];
        int at, version = -1;
        BitmapShader shader;
    }

    private static BitmapShader field(Tex t) {
        Field f = (Field) t.cache;
        if (f == null) {
            f = new Field();
            for (int i = 0; i < f.ring.length; i++) {
                f.ring[i] = Bitmap.createBitmap(t.w, t.h, Bitmap.Config.ARGB_8888);
                f.ring[i].setHasAlpha(false);
            }
            t.cache = f;
        }
        if (f.version != t.version) {
            f.version = t.version;
            f.at = (f.at + 1) % f.ring.length;
            Bitmap b = f.ring[f.at];
            b.setPixels(t.argb, 0, t.w, 0, 0, t.w, t.h);
            f.shader = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            f.shader.setFilterMode(BitmapShader.FILTER_MODE_LINEAR);
        }
        return f.shader;
    }

    @Override
    public void effect(int shader, Shape clip, float l, float t, float r, float b, float[] u, Tex noise, Tex field) {
        RuntimeShader s = effects[shader];
        if (effectNoise[shader] != noise) {
            effectNoise[shader] = noise;
            s.setInputShader("noise", tiled(noise));
        }
        if (field != null) s.setInputShader("field", field(field));
        s.setFloatUniform("u", u);
        paint.setShader(s);
        if (clip == null) c.drawRect(l, t, r, b, paint);
        else c.drawPath(path(clip), paint);
    }

    private LinearGradient gradient(float y0, float y1, int top, int low) {
        long key = ((long) (31 * (31 * Float.floatToIntBits(y0) + Float.floatToIntBits(y1)) + top) << 32) ^ (low * 0x9E3779B1L);
        LinearGradient g = grads.get(key);
        if (g == null) {
            g = new LinearGradient(0, y0, 0, y1, top, low, Shader.TileMode.CLAMP);
            grads.put(key, g);
        }
        return g;
    }

    @Override
    public void fillGrad(Shape s, float y0, float y1, int top, int low) {
        grad.setShader(gradient(y0, y1, top, low));
        c.drawPath(path(s), grad);
    }

    @Override
    public void logo(String s, float x, float y, float size, int top, int low, int edge, float width, int align) {
        logo.setTextSize(size);
        logo.setTextAlign(align(align));
        logo.setShader(null);
        logo.setStyle(Paint.Style.STROKE);
        logo.setStrokeWidth(width);
        logo.setColor(edge);
        c.drawText(s, x, y, logo);
        logo.setStyle(Paint.Style.FILL);
        logo.setColor(0xFFFFFFFF);
        logo.setShader(gradient(y - size * 0.86f, y + size * 0.08f, top, low));
        c.drawText(s, x, y, logo);
    }

    private static Paint.Align align(int a) {
        return a == CENTER ? Paint.Align.CENTER : a == RIGHT ? Paint.Align.RIGHT : Paint.Align.LEFT;
    }

    private void font(float size, boolean heavy) {
        text.setTextSize(size);
        text.setTypeface(heavy ? bold : regular);
    }

    @Override
    public void text(String s, float x, float y, float size, int color, int align, boolean heavy) {
        font(size, heavy);
        text.setColor(color);
        text.setTextAlign(align(align));
        c.drawText(s, x, y, text);
    }

    @Override
    public float textWidth(String s, float size, boolean heavy) {
        font(size, heavy);
        return text.measureText(s);
    }
}
