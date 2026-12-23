package io.github.capsopasme.snowyhitch.game;

/** 一张带锚点的贴图：(l,t) 是左上角相对锚点的设计坐标 */
final class Sprite {
    final Tex tex;
    final float l, t, w, h;

    Sprite(Tex tex, float l, float t, float w, float h) {
        this.tex = tex;
        this.l = l;
        this.t = t;
        this.w = w;
        this.h = h;
    }

    void draw(Gfx g, int color) {
        g.tex(tex, l, t, l + w, t + h, color);
    }

    void draw(Gfx g) {
        g.tex(tex, l, t, l + w, t + h, 0xFFFFFFFF);
    }

    void at(Gfx g, float x, float y, float deg, float sx, float sy, int color) {
        g.save();
        g.translate(x, y);
        if (deg != 0) g.rotate(deg);
        if (sx != 1 || sy != 1) g.scale(sx, sy);
        draw(g, color);
        g.restore();
    }

    void at(Gfx g, float x, float y, float deg) {
        at(g, x, y, deg, 1, 1, 0xFFFFFFFF);
    }
}
