package io.github.capsopasme.snowyhitch.game;

/** 与平台无关的路径。安卓端和电脑预览端各自把它翻译成自己的 Path，并缓存在 cache 里。 */
public final class Shape {
    public static final float MOVE = 0, LINE = 1, QUAD = 2, CUBIC = 3, CLOSE = 4;

    public float[] d;
    public int n;
    public Object cache;
    public boolean changed = true;

    public Shape() { this(32); }

    public Shape(int cap) { d = new float[Math.max(8, cap)]; }

    public Shape reset() {
        n = 0;
        changed = true;
        return this;
    }

    private void room(int k) {
        if (n + k > d.length) d = java.util.Arrays.copyOf(d, Math.max(d.length * 2, n + k));
        changed = true;
    }

    public Shape move(float x, float y) {
        room(3);
        d[n++] = MOVE;
        d[n++] = x;
        d[n++] = y;
        return this;
    }

    public Shape line(float x, float y) {
        room(3);
        d[n++] = LINE;
        d[n++] = x;
        d[n++] = y;
        return this;
    }

    public Shape quad(float cx, float cy, float x, float y) {
        room(5);
        d[n++] = QUAD;
        d[n++] = cx;
        d[n++] = cy;
        d[n++] = x;
        d[n++] = y;
        return this;
    }

    public Shape cubic(float ax, float ay, float bx, float by, float x, float y) {
        room(7);
        d[n++] = CUBIC;
        d[n++] = ax;
        d[n++] = ay;
        d[n++] = bx;
        d[n++] = by;
        d[n++] = x;
        d[n++] = y;
        return this;
    }

    public Shape close() {
        room(1);
        d[n++] = CLOSE;
        return this;
    }

    /** 便捷构造：依次连接的多边形，参数为 x0,y0,x1,y1... */
    public static Shape poly(float... p) {
        Shape s = new Shape(p.length * 2 + 2);
        s.move(p[0], p[1]);
        for (int i = 2; i < p.length; i += 2) s.line(p[i], p[i + 1]);
        return s.close();
    }
}
