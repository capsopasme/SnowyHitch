package io.github.capsopasme.snowyhitch.game;

public final class Col {
    private Col() {}

    public static int a(int color, float alpha) {
        int al = (int) ((color >>> 24) * (alpha < 0 ? 0 : alpha > 1 ? 1 : alpha) + 0.5f);
        return (al << 24) | (color & 0xFFFFFF);
    }

    public static int mix(int x, int y, float t) {
        if (t <= 0) return x;
        if (t >= 1) return y;
        int a = (x >>> 24) + Math.round(((y >>> 24) - (x >>> 24)) * t);
        int r = ((x >> 16) & 255) + Math.round((((y >> 16) & 255) - ((x >> 16) & 255)) * t);
        int g = ((x >> 8) & 255) + Math.round((((y >> 8) & 255) - ((x >> 8) & 255)) * t);
        int b = (x & 255) + Math.round(((y & 255) - (x & 255)) * t);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    /** 逐通道相乘（贴图着色用），透明度也相乘 */
    public static int mul(int x, int y) {
        int a = (x >>> 24) * (y >>> 24) / 255;
        int r = ((x >> 16) & 255) * ((y >> 16) & 255) / 255;
        int g = ((x >> 8) & 255) * ((y >> 8) & 255) / 255;
        int b = (x & 255) * (y & 255) / 255;
        return (a << 24) | (r << 16) | (g << 8) | b;
    }
}
