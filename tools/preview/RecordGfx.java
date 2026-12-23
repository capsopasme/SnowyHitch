import io.github.capsopasme.snowyhitch.game.*;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;

/** 把绘制指令录成二进制流，交给 render.py 用 Skia（同一份着色器源码）画出来。 */
final class RecordGfx implements Gfx {
    private final DataOutputStream out;
    private final Map<Tex, Integer> ids = new HashMap<>();
    private final Map<Tex, Integer> versions = new HashMap<>();
    private final FontMetrics[] metrics = new FontMetrics[2];

    RecordGfx(DataOutputStream out) throws IOException {
        this.out = out;
        java.awt.Graphics2D g = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics();
        for (int i = 0; i < 2; i++) metrics[i] = g.getFontMetrics(new Font("Noto Sans CJK SC", i == 0 ? Font.PLAIN : Font.BOLD, 100));
        for (int i = 0; i < Shaders.COUNT; i++) {
            op(19);
            out.writeByte(i);
            str(Shaders.SRC[i]);
        }
    }

    private void op(int o) {
        try {
            out.writeByte(o);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void floats(float... f) {
        try {
            for (float v : f) out.writeFloat(v);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void num(int v) {
        try {
            out.writeInt(v);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void str(String s) {
        try {
            byte[] b = s.getBytes("UTF-8");
            out.writeInt(b.length);
            out.write(b);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void shape(Shape s) {
        num(s.n);
        for (int i = 0; i < s.n; i++) floats(s.d[i]);
    }

    private int tex(Tex t) {
        Integer id = ids.get(t);
        if (id != null && t.version == versions.getOrDefault(t, 0)) return id;
        versions.put(t, t.version);
        if (id == null) id = ids.size();
        ids.put(t, id);
        if (t.file != null) {
            op(20);
            num(id);
            str(t.file);
            return id;
        }
        op(18);
        num(id);
        num(t.w);
        num(t.h);
        op(t.alpha != null ? 1 : 0);
        try {
            if (t.alpha != null) {
                out.write(t.alpha);
            } else {
                ByteBuffer b = ByteBuffer.allocate(t.w * t.h * 4);
                b.asIntBuffer().put(t.argb);
                out.write(b.array());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return id;
    }

    /** 结束一帧，render.py 会把它存成 name.png */
    void end(String name) {
        op(0);
        str(name);
    }

    public void save() {
        op(1);
    }

    public void restore() {
        op(2);
    }

    public void translate(float x, float y) {
        op(3);
        floats(x, y);
    }

    public void scale(float x, float y) {
        op(4);
        floats(x, y);
    }

    public void rotate(float d) {
        op(5);
        floats(d);
    }

    public void skew(float ky) {
        op(6);
        floats(ky);
    }

    public void rect(float l, float t, float r, float b, int c) {
        op(7);
        floats(l, t, r, b);
        num(c);
    }

    public void circle(float x, float y, float r, int c) {
        op(8);
        floats(x, y, r);
        num(c);
    }

    public void line(float x1, float y1, float x2, float y2, float w, int c) {
        op(9);
        floats(x1, y1, x2, y2, w);
        num(c);
    }

    public void fill(Shape s, int c) {
        op(10);
        shape(s);
        num(c);
    }

    public void stroke(Shape s, float w, int c) {
        op(11);
        shape(s);
        floats(w);
        num(c);
    }

    public void tex(Tex t, float l, float top, float r, float b, int c) {
        int id = tex(t);
        op(12);
        num(id);
        floats(l, top, r, b);
        num(c);
    }

    public void mesh(Tex t, int nx, int ny, float[] xy, int c) {
        int id = tex(t);
        op(21);
        num(id);
        num(nx);
        num(ny);
        for (int i = 0; i < (nx + 1) * (ny + 1) * 2; i++) floats(xy[i]);
        num(c);
    }

    public void strip(float[] xy, int[] colors, int n) {
        op(13);
        num(n);
        for (int i = 0; i < n * 2; i++) floats(xy[i]);
        for (int i = 0; i < n; i++) num(colors[i]);
    }

    public void effect(int shader, Shape clip, float l, float t, float r, float b, float[] u, Tex noise, Tex field) {
        int id = tex(noise), id2 = field == null ? -1 : tex(field);
        op(14);
        op(shader);
        op(clip != null ? 1 : 0);
        if (clip != null) shape(clip);
        floats(l, t, r, b);
        floats(u);
        num(id);
        num(id2);
    }

    public void fillGrad(Shape s, float y0, float y1, int top, int low) {
        op(15);
        shape(s);
        floats(y0, y1);
        num(top);
        num(low);
    }

    public void logo(String s, float x, float y, float size, int top, int low, int edge, float width, int align) {
        op(17);
        str(s);
        floats(x, y, size);
        num(top);
        num(low);
        num(edge);
        floats(width);
        op(align);
    }

    public void text(String s, float x, float y, float size, int color, int align, boolean bold) {
        op(16);
        str(s);
        floats(x, y, size);
        num(color);
        op(align);
        op(bold ? 1 : 0);
    }

    public float textWidth(String s, float size, boolean bold) {
        return metrics[bold ? 1 : 0].stringWidth(s) * size / 100f;
    }
}
