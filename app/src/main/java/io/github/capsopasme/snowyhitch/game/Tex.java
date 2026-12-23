package io.github.capsopasme.snowyhitch.game;

/** 开局烘焙出来的贴图。alpha 非空表示单通道墨稿（绘制时着色），否则是彩色图。 */
public final class Tex {
    public final int w, h;
    public final byte[] alpha;
    public final int[] argb; // 未预乘
    public Object cache;     // 平台端的位图对象

    public Tex(int w, int h, byte[] alpha) {
        this.w = w;
        this.h = h;
        this.alpha = alpha;
        this.argb = null;
    }

    public Tex(int w, int h, int[] argb) {
        this.w = w;
        this.h = h;
        this.alpha = null;
        this.argb = argb;
    }
}
