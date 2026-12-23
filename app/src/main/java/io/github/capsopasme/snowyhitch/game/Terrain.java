package io.github.capsopasme.snowyhitch.game;

/**
 * 雪坡高度场：固定间距采样，环形缓冲。y 向下为正，整体一路下坡。
 * 断崖用“台沿”标记：该点到下一点之间保持台面高度，到下一点处垂直落下。
 */
public final class Terrain {
    public static final double DX = 10;
    private static final int CAP = 4096; // 4 万单位，足够覆盖雪崩身后到前方
    private static final int MASK = CAP - 1;

    private final double[] ys = new double[CAP];
    private final boolean[] gaps = new boolean[CAP];
    private final boolean[] ledges = new boolean[CAP];
    private long count; // 已生成的采样数

    public void reset() {
        count = 0;
    }

    public void push(double y, boolean gap) {
        int i = (int) (count & MASK);
        ys[i] = y;
        gaps[i] = gap;
        ledges[i] = false;
        count++;
    }

    /** 从当前末点垂直落到 y（下一个采样位置） */
    public void drop(double y) {
        if (count > 0) ledges[(int) ((count - 1) & MASK)] = true;
        push(y, false);
    }

    /** 已生成范围的右端 x */
    public double endX() {
        return count == 0 ? 0 : (count - 1) * DX;
    }

    public double endY() {
        return count == 0 ? 0 : ys[(int) ((count - 1) & MASK)];
    }

    private long first() {
        return Math.max(0, count - CAP);
    }

    private long index(double x) {
        long i = (long) Math.floor(x / DX);
        long lo = first();
        if (i < lo) return lo;
        if (i > count - 2) return Math.max(lo, count - 2);
        return i;
    }

    public double y(double x) {
        long i = index(x);
        double t = x / DX - i;
        if (t < 0) t = 0;
        double a = ys[(int) (i & MASK)];
        if (ledges[(int) (i & MASK)] && t < 1) return a;
        double b = ys[(int) ((i + 1) & MASK)];
        return a + (b - a) * t;
    }

    /** dy/dx。断崖的立面不算坡度 */
    public double slope(double x) {
        long i = index(x);
        double f = Math.max(0, Math.min(1, x / DX - i));
        long j = f < 0.5 ? i - 1 : i + 1;
        double wj = Math.abs(f - 0.5), wi = 1 - wj;
        double sum = 0, weight = 0;
        if (flat(i)) {
            sum += wi * rise(i);
            weight += wi;
        }
        if (flat(j)) {
            sum += wj * rise(j);
            weight += wj;
        }
        if (weight > 1e-9) return sum / weight;
        return flat(i - 1) ? rise(i - 1) : Level.BASE;
    }

    private boolean flat(long i) {
        return i >= first() && i < count - 1 && !ledges[(int) (i & MASK)];
    }

    private double rise(long i) {
        return (ys[(int) ((i + 1) & MASK)] - ys[(int) (i & MASK)]) / DX;
    }

    public double angle(double x) {
        return Math.atan(slope(x));
    }

    /** 冰裂缝：这里没有地面 */
    public boolean gap(double x) {
        long i = index(x);
        return gaps[(int) (i & MASK)] && gaps[(int) ((i + 1) & MASK)];
    }

    /** (from, to] 内第一处断崖立面的 x；没有返回 -1 */
    public double ledge(double from, double to) {
        for (long i = Math.max(first(), (long) Math.floor(from / DX) - 1); i < count - 1; i++) {
            double x = (i + 1) * DX;
            if (x > to) break;
            if (x > from && ledges[(int) (i & MASK)]) return x;
        }
        return -1;
    }

    /** 把 [from, to] 的地表折线写进 xs、out（断崖处有两个同 x 的点），返回点数 */
    public int outline(double from, double to, double[] xs, double[] out) {
        int n = 0;
        long i = index(from);
        xs[n] = from;
        out[n++] = y(from);
        for (i = i + 1; i * DX < to && n < xs.length - 3; i++) {
            boolean after = i > 0 && ledges[(int) ((i - 1) & MASK)] && i - 1 >= first();
            if (after) {
                xs[n] = i * DX;
                out[n++] = ys[(int) ((i - 1) & MASK)];
            }
            xs[n] = i * DX;
            out[n++] = ys[(int) (i & MASK)];
        }
        xs[n] = to;
        out[n++] = y(to);
        return n;
    }
}
