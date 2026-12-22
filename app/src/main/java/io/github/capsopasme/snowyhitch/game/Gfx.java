package io.github.capsopasme.snowyhitch.game;

/** 游戏只通过这个接口画图：手机上是 Canvas，电脑预览是 Java2D。颜色一律 0xAARRGGBB。 */
public interface Gfx {
    int LEFT = 0, CENTER = 1, RIGHT = 2;

    void save();

    void restore();

    void translate(float x, float y);

    void scale(float sx, float sy);

    void rotate(float degrees);

    void rect(float l, float t, float r, float b, int color);

    /** 竖直线性渐变矩形 */
    void vGradient(float l, float t, float r, float b, int top, int bottom);

    void circle(float x, float y, float r, int color);

    void oval(float l, float t, float r, float b, int color);

    void roundRect(float l, float t, float r, float b, float radius, int color);

    /** 圆头线段 */
    void line(float x1, float y1, float x2, float y2, float width, int color);

    void fill(Shape s, int color);

    void fillGradient(Shape s, float y0, float y1, int c0, int c1);

    void stroke(Shape s, float width, int color);

    /** 中心最亮、向外淡出的光晕 */
    void glow(float x, float y, float r, int color);

    /** y 是文字基线 */
    void text(String s, float x, float y, float size, int color, int align, boolean bold);

    float textWidth(String s, float size, boolean bold);
}
