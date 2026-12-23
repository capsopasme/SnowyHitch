package io.github.capsopasme.snowyhitch.game;

/** 界面图标：全部用粗线条现画，代替文字说明。(x, y) 是中心，r 是半径 */
final class Icons {
    private Icons() {}

    static final int MUSIC = 0, SOUND = 1, VIBRATE = 2, LIST = 3, HOME = 4, AGAIN = 5, PLAY = 6, PAUSE = 7, LOCK = 8,
            FLAG = 9, CLAW = 10, SLIDE = 11, STOMP = 12, COMBO = 13, BALL = 14, ROPE = 15, GAP = 16, ROOF = 17, STAR = 18,
            BACK = 19;

    private static final Shape S = new Shape(256);

    static void draw(Gfx g, int icon, float x, float y, float r, int c) {
        float w = r * 0.24f;
        S.reset();
        switch (icon) {
            case MUSIC:
                g.circle(x - r * 0.42f, y + r * 0.55f, r * 0.3f, c);
                g.circle(x + r * 0.5f, y + r * 0.38f, r * 0.3f, c);
                S.move(x - r * 0.16f, y + r * 0.52f).line(x - r * 0.16f, y - r * 0.62f).line(x + r * 0.76f, y - r * 0.8f)
                        .line(x + r * 0.76f, y + r * 0.36f);
                g.stroke(S, w, c);
                g.line(x - r * 0.16f, y - r * 0.4f, x + r * 0.76f, y - r * 0.58f, w, c);
                break;
            case SOUND:
                S.move(x - r * 0.82f, y - r * 0.28f).line(x - r * 0.44f, y - r * 0.28f).line(x - r * 0.02f, y - r * 0.68f)
                        .line(x - r * 0.02f, y + r * 0.68f).line(x - r * 0.44f, y + r * 0.28f).line(x - r * 0.82f, y + r * 0.28f).close();
                g.fill(S, c);
                g.stroke(S, w * 0.7f, c);
                arc(g, x, y, r * 0.42f, w, c);
                arc(g, x, y, r * 0.8f, w, c);
                break;
            case VIBRATE:
                Foes.box(S, x - r * 0.36f, y - r * 0.72f, x + r * 0.36f, y + r * 0.72f, r * 0.16f);
                g.stroke(S, w, c);
                g.line(x - r * 0.1f, y + r * 0.44f, x + r * 0.1f, y + r * 0.44f, w * 0.8f, c);
                for (int i = -1; i <= 1; i += 2) {
                    g.line(x + i * r * 0.66f, y - r * 0.34f, x + i * r * 0.66f, y + r * 0.34f, w * 0.85f, c);
                    g.line(x + i * r * 0.94f, y - r * 0.16f, x + i * r * 0.94f, y + r * 0.16f, w * 0.85f, c);
                }
                break;
            case LIST:
                for (int i = -1; i <= 1; i++) {
                    float yy = y + i * r * 0.56f;
                    g.circle(x - r * 0.64f, yy, r * 0.16f, c);
                    g.line(x - r * 0.24f, yy, x + r * 0.74f, yy, w, c);
                }
                break;
            case HOME:
                S.move(x - r * 0.86f, y - r * 0.02f).line(x, y - r * 0.8f).line(x + r * 0.86f, y - r * 0.02f);
                g.stroke(S, w, c);
                S.reset();
                S.move(x - r * 0.56f, y - r * 0.12f).line(x - r * 0.56f, y + r * 0.74f).line(x + r * 0.56f, y + r * 0.74f)
                        .line(x + r * 0.56f, y - r * 0.12f);
                g.stroke(S, w, c);
                break;
            case AGAIN:
                for (int i = 0; i <= 18; i++) {
                    float a = -0.9f + i * 0.292f;
                    float px = x + (float) Math.cos(a) * r * 0.66f, py = y + (float) Math.sin(a) * r * 0.66f;
                    if (i == 0) S.move(px, py);
                    else S.line(px, py);
                }
                g.stroke(S, w, c);
                S.reset();
                S.move(x + r * 0.78f, y - r * 0.92f).line(x + r * 0.74f, y - r * 0.24f).line(x + r * 0.08f, y - r * 0.46f).close();
                g.fill(S, c);
                break;
            case PLAY:
                S.move(x - r * 0.46f, y - r * 0.68f).line(x + r * 0.72f, y).line(x - r * 0.46f, y + r * 0.68f).close();
                g.fill(S, c);
                g.stroke(S, w, c);
                break;
            case PAUSE:
                g.line(x - r * 0.36f, y - r * 0.58f, x - r * 0.36f, y + r * 0.58f, r * 0.36f, c);
                g.line(x + r * 0.36f, y - r * 0.58f, x + r * 0.36f, y + r * 0.58f, r * 0.36f, c);
                break;
            case LOCK:
                Foes.box(S, x - r * 0.56f, y - r * 0.08f, x + r * 0.56f, y + r * 0.74f, r * 0.14f);
                g.fill(S, c);
                S.reset();
                S.move(x - r * 0.34f, y - r * 0.08f).line(x - r * 0.34f, y - r * 0.4f).cubic(x - r * 0.34f, y - r * 0.92f,
                        x + r * 0.34f, y - r * 0.92f, x + r * 0.34f, y - r * 0.4f).line(x + r * 0.34f, y - r * 0.08f);
                g.stroke(S, w * 0.85f, c);
                break;
            case FLAG:
                g.line(x - r * 0.5f, y - r * 0.8f, x - r * 0.5f, y + r * 0.82f, w, c);
                S.move(x - r * 0.5f, y - r * 0.76f).line(x + r * 0.76f, y - r * 0.38f).line(x - r * 0.5f, y + r * 0.04f).close();
                g.fill(S, c);
                g.stroke(S, w * 0.6f, c);
                break;
            case CLAW: // 三道爪痕
                for (int i = -1; i <= 1; i++) {
                    float k = i * r * 0.5f;
                    S.reset();
                    S.move(x + k + r * 0.42f, y - r * 0.82f).quad(x + k + r * 0.1f, y + r * 0.1f, x + k - r * 0.46f, y + r * 0.82f)
                            .quad(x + k - r * 0.24f, y - r * 0.02f, x + k + r * 0.42f, y - r * 0.82f).close();
                    g.fill(S, c);
                    g.stroke(S, w * 0.5f, c);
                }
                break;
            case SLIDE:
                g.line(x - r * 0.86f, y + r * 0.72f, x + r * 0.86f, y + r * 0.72f, w, c);
                g.circle(x - r * 0.5f, y - r * 0.18f, r * 0.26f, c);
                S.move(x - r * 0.4f, y + r * 0.32f).line(x + r * 0.2f, y + r * 0.16f).line(x + r * 0.8f, y + r * 0.4f);
                g.stroke(S, w * 1.3f, c);
                g.line(x - r * 0.1f, y - r * 0.74f, x + r * 0.8f, y - r * 0.74f, w, c);
                break;
            case STOMP:
                g.line(x, y - r * 0.86f, x, y + r * 0.16f, w * 1.2f, c);
                S.move(x - r * 0.46f, y - r * 0.2f).line(x, y + r * 0.3f).line(x + r * 0.46f, y - r * 0.2f);
                g.stroke(S, w * 1.2f, c);
                g.line(x - r * 0.72f, y + r * 0.74f, x + r * 0.72f, y + r * 0.74f, w * 1.2f, c);
                break;
            case COMBO:
                for (int i = 0; i < 3; i++) {
                    float k = (i - 1) * r * 0.62f;
                    S.reset();
                    S.move(x + k - r * 0.26f, y - r * 0.56f).line(x + k + r * 0.24f, y).line(x + k - r * 0.26f, y + r * 0.56f);
                    g.stroke(S, w * 1.1f, c);
                }
                break;
            case BALL:
                S.move(x + r * 0.84f, y - r * 0.5f).cubic(x + r * 0.2f, y - r * 1.0f, x - r * 0.7f, y - r * 0.7f, x - r * 0.62f, y + r * 0.1f);
                g.stroke(S, w, c);
                g.circle(x + r * 0.12f, y + r * 0.34f, r * 0.42f, c);
                S.reset();
                S.move(x + r * 0.5f, y - r * 0.86f).line(x + r * 0.92f, y - r * 0.44f).line(x + r * 0.36f, y - r * 0.2f);
                g.stroke(S, w, c);
                break;
            case ROPE:
                S.move(x - r * 0.9f, y - r * 0.6f).quad(x, y - r * 0.1f, x + r * 0.9f, y - r * 0.3f);
                g.stroke(S, w, c);
                for (int i = -1; i <= 1; i++) {
                    float xx = x + i * r * 0.52f, yy = y - r * (0.34f - (i + 1) * 0.04f);
                    S.reset();
                    S.move(xx - r * 0.2f, yy).line(xx + r * 0.2f, yy).line(xx, yy + r * 0.6f).close();
                    g.fill(S, c);
                }
                break;
            case GAP:
                S.move(x - r * 0.9f, y + r * 0.1f).line(x - r * 0.4f, y + r * 0.1f).line(x - r * 0.3f, y + r * 0.84f);
                g.stroke(S, w, c);
                S.reset();
                S.move(x + r * 0.9f, y + r * 0.1f).line(x + r * 0.4f, y + r * 0.1f).line(x + r * 0.3f, y + r * 0.84f);
                g.stroke(S, w, c);
                S.reset();
                S.move(x - r * 0.62f, y - r * 0.2f).quad(x, y - r * 1.06f, x + r * 0.62f, y - r * 0.2f);
                g.stroke(S, w, c);
                break;
            case ROOF:
                S.move(x - r * 0.88f, y + r * 0.1f).line(x, y - r * 0.6f).line(x + r * 0.88f, y + r * 0.1f).close();
                g.fill(S, c);
                g.line(x - r * 0.5f, y + r * 0.3f, x - r * 0.5f, y + r * 0.76f, w, c);
                g.line(x + r * 0.5f, y + r * 0.3f, x + r * 0.5f, y + r * 0.76f, w, c);
                break;
            case STAR:
                star(S, x, y, r);
                g.fill(S, c);
                break;
            default: // BACK
                S.move(x + r * 0.3f, y - r * 0.66f).line(x - r * 0.42f, y).line(x + r * 0.3f, y + r * 0.66f);
                g.stroke(S, w * 1.3f, c);
                break;
        }
    }

    static void star(Shape s, float x, float y, float r) {
        s.reset();
        for (int i = 0; i < 10; i++) {
            double a = -Math.PI / 2 + i * Math.PI / 5;
            float k = i % 2 == 0 ? r : r * 0.46f;
            float px = x + (float) Math.cos(a) * k, py = y + (float) Math.sin(a) * k;
            if (i == 0) s.move(px, py);
            else s.line(px, py);
        }
        s.close();
    }

    private static void arc(Gfx g, float x, float y, float r, float w, int c) {
        S.reset();
        for (int i = 0; i <= 8; i++) {
            float a = -0.8f + i * 0.2f;
            float px = x + r * 0.18f + (float) Math.cos(a) * r, py = y + (float) Math.sin(a) * r;
            if (i == 0) S.move(px, py);
            else S.line(px, py);
        }
        g.stroke(S, w, c);
    }
}
