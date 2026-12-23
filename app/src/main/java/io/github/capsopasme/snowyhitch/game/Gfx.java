package io.github.capsopasme.snowyhitch.game;

/** 游戏只通过这个接口画图：手机上是 Canvas + AGSL，电脑预览用 Skia 重放。颜色一律 0xAARRGGBB。 */
public interface Gfx {
    int LEFT = 0, CENTER = 1, RIGHT = 2;

    void save();

    void restore();

    void translate(float x, float y);

    void scale(float sx, float sy);

    void rotate(float degrees);

    /** y 随 x 线性偏移（贴着斜坡的屋子用） */
    void skew(float ky);

    void rect(float l, float t, float r, float b, int color);

    void circle(float x, float y, float r, int color);

    /** 圆头线段 */
    void line(float x1, float y1, float x2, float y2, float width, int color);

    void fill(Shape s, int color);

    void stroke(Shape s, float width, int color);

    /** 贴图。单通道贴图用 color 着色；彩色贴图与 color 相乘（白色即原样） */
    void tex(Tex t, float l, float top, float r, float b, int color);

    /** 网格变形贴图：xy 是 (nx+1)*(ny+1) 个顶点，按行排列，对应贴图上的均匀网格 */
    void mesh(Tex t, int nx, int ny, float[] xy, int color);

    /** 带顶点色的三角带，xy 依次为 x0,y0,x1,y1…，n 为顶点数 */
    void strip(float[] xy, int[] colors, int n);

    /**
     * 用 {@link Shaders} 里的着色器填充矩形（clip 非空时填充该路径），u 为浮点参数。
     * field 是每帧改写的数据贴图，不用时传 null
     */
    void effect(int shader, Shape clip, float l, float t, float r, float b, float[] u, Tex noise, Tex field);

    /** 上下渐变填充路径：y0 处为 top 色，y1 处为 low 色 */
    void fillGrad(Shape s, float y0, float y1, int top, int low);

    /** 粗描边的渐变大字（标题、连击数）。y 是基线 */
    void logo(String s, float x, float y, float size, int top, int low, int edge, float width, int align);

    /** y 是文字基线 */
    void text(String s, float x, float y, float size, int color, int align, boolean bold);

    float textWidth(String s, float size, boolean bold);
}
