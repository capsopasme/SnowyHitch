package io.github.capsopasme.snowyhitch.game;

/** 可设种子的小随机数（xorshift），关卡、装饰和测试都用它，保证可复现。 */
public final class Rng {
    private long s;

    public Rng(long seed) { seed(seed); }

    public void seed(long seed) {
        s = seed * 0x9E3779B97F4A7C15L + 0x632BE59BD9B4E019L;
        if (s == 0) s = 1;
    }

    public long next() {
        s ^= s << 13;
        s ^= s >>> 7;
        s ^= s << 17;
        return s;
    }

    /** [0,1) */
    public float f() { return (next() >>> 40) * (1f / (1 << 24)); }

    public float range(float a, float b) { return a + (b - a) * f(); }

    /** [0,n) */
    public int i(int n) { return (int) ((next() >>> 33) % n); }

    public boolean chance(float p) { return f() < p; }

    /** 固定输入固定输出的散列，[0,1)。用于无状态的装饰细节。 */
    public static float hash(long n) {
        n = (n ^ (n >>> 30)) * 0xBF58476D1CE4E5B9L;
        n = (n ^ (n >>> 27)) * 0x94D049BB133111EBL;
        n ^= n >>> 31;
        return (n >>> 40) * (1f / (1 << 24));
    }
}
