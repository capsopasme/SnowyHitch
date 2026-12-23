package io.github.capsopasme.snowyhitch.game;

/**
 * 贴图。alpha 非空表示单通道墨稿（绘制时着色）；argb 是开局烘焙的彩色图；
 * file 非空表示来自 assets/art/ 的图片，由平台端解码后放进 cache。
 */
public final class Tex {
    public final int w, h;
    public final byte[] alpha;
    public final int[] argb; // 未预乘
    public final String file;
    public Object cache;     // 平台端的位图对象
    public int version;      // 每次改写 argb 后加一，平台端据此重新上传

    public Tex(int w, int h, byte[] alpha) {
        this.w = w;
        this.h = h;
        this.alpha = alpha;
        this.argb = null;
        this.file = null;
    }

    public Tex(int w, int h, int[] argb) {
        this.w = w;
        this.h = h;
        this.alpha = null;
        this.argb = argb;
        this.file = null;
    }

    public Tex(String file, int w, int h) {
        this.w = w;
        this.h = h;
        this.alpha = null;
        this.argb = null;
        this.file = file;
    }
}
