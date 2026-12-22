package io.github.capsopasme.snowyhitch.game;

/** 雪坡高度场：固定间距采样，环形缓冲。y 向下为正，整体一路下坡。 */
public final class Terrain {
    public static final double DX = 10;
    private static final int CAP = 4096; // 4 万单位，足够覆盖雪崩身后到前方
    private static final int MASK = CAP - 1;

    private final double[] ys = new double[CAP];
    private final boolean[] gaps = new boolean[CAP];
    private long count; // 已生成的采样数

    public void reset() {
        count = 0;
    }

    public void push(double y, boolean gap) {
        int i = (int) (count & MASK);
        ys[i] = y;
        gaps[i] = gap;
        count++;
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
        double b = ys[(int) ((i + 1) & MASK)];
        return a + (b - a) * t;
    }

    /** dy/dx */
    public double slope(double x) {
        return (y(x + DX * 0.5) - y(x - DX * 0.5)) / DX;
    }

    public double angle(double x) {
        return Math.atan(slope(x));
    }

    /** 冰裂缝：这里没有地面 */
    public boolean gap(double x) {
        long i = index(x);
        return gaps[(int) (i & MASK)] && gaps[(int) ((i + 1) & MASK)];
    }
}
