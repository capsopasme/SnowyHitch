package io.github.capsopasme.snowyhitch.game;

import java.util.ArrayList;

/**
 * 关卡生成：把一段段地形（缓坡、跳台、断崖、连阶、冰裂缝……）接在一起，顺手摆放物件。
 * 每段首尾的坡度都等于基准坡度，所以接缝永远是平滑的；落差只向下。
 * 跳跃路线上的铃铛不在这里定位置，而是登记起点，由 World 按飞行物理推算。
 */
final class Level {
    static final double BASE = 0.27; // 基准下坡
    static final double UNITS_PER_M = 40;

    private final Terrain ter;
    private final ArrayList<Entity> list;
    private final ArrayList<double[]> arcs; // 待撒铃铛的轨迹 {起点 x, 1 起跳 / 0 直接冲出}
    private final Rng rng;

    private double nextMountX, nextPowerX, lastHazardX;
    private int lastChunk = -1;
    private int lastMount = -1;
    private int chunks;

    Level(Terrain ter, ArrayList<Entity> list, ArrayList<double[]> arcs, Rng rng) {
        this.ter = ter;
        this.list = list;
        this.arcs = arcs;
        this.rng = rng;
    }

    void reset() {
        ter.reset();
        list.clear();
        arcs.clear();
        lastChunk = -1;
        lastMount = -1;
        chunks = 0;
        nextMountX = 2600;
        nextPowerX = 9000;
        lastHazardX = 4200; // 开局先给一段安全距离
        // 出发台：先平一点，再进入下坡
        double y = 0;
        for (double x = 0; x <= 1600; x += Terrain.DX) {
            double s = x < 500 ? 0.08 : x < 900 ? 0.08 + (BASE - 0.08) * smooth((x - 500) / 400) : BASE;
            ter.push(y, false);
            y += s * Terrain.DX;
        }
    }

    private static double smooth(double t) {
        if (t < 0) return 0;
        if (t > 1) return 1;
        return t * t * (3 - 2 * t);
    }

    void ensure(double x) {
        while (ter.endX() < x) chunk();
    }

    private interface Profile {
        /** 相对基准坡的偏移（向下为正），t 从 0 到 1，首尾应为 0 或常量衔接 */
        double at(double t);
    }

    private double segment(double len, double drop, Profile p) {
        double x0 = ter.endX(), y0 = ter.endY();
        int n = (int) Math.round(len / Terrain.DX);
        for (int i = 1; i <= n; i++) {
            double t = i / (double) n;
            ter.push(y0 + BASE * i * Terrain.DX + drop * smooth(t) + (p == null ? 0 : p.at(t)), false);
        }
        return x0;
    }

    private void void_(double len, double drop) {
        double y0 = ter.endY();
        int n = (int) Math.round(len / Terrain.DX);
        for (int i = 1; i <= n; i++) ter.push(y0 + drop * i / n, true);
    }

    private double roll(double len, double amp) {
        return segment(len, 0, t -> amp * 0.5 * (1 - Math.cos(2 * Math.PI * t)));
    }

    private double meters() {
        return ter.endX() / UNITS_PER_M;
    }

    /** 垂直落差：台面走到头，直接掉下去 h */
    private double step(double h) {
        double x = ter.endX() + Terrain.DX;
        ter.drop(ter.endY() + BASE * Terrain.DX + h);
        return x;
    }

    private void jumpArc(double x) {
        arcs.add(new double[]{x, 1});
    }

    private void fallArc(double x) {
        arcs.add(new double[]{x, 0});
    }

    private static final int ROLLS = 0, KICKER = 1, CABINS = 2, ROPE = 3, ROCKS = 4, SNOWMEN = 5, STEEP = 6,
            CREVASSE = 7, CLIFF = 8, TERRACES = 9, BIG_DROP = 10;
    private static final int[] WEIGHT = {14, 10, 10, 9, 11, 7, 6, 8, 11, 7, 7};

    private int pick(double m) {
        int type;
        do {
            int roll = rng.i(100);
            for (type = 0; type < WEIGHT.length - 1 && roll >= WEIGHT[type]; type++) roll -= WEIGHT[type];
        } while (type == lastChunk || (type == CREVASSE && m < 450) || (type == CABINS && chunks < 3)
                || (type == BIG_DROP && m < 120));
        return type;
    }

    private void chunk() {
        chunks++;
        double m = meters();
        double hard = Math.min(1, m / 3000);
        // 开局固定先来一段连阶和一处断崖，落差感一上来就有
        int type = chunks == 1 ? TERRACES : chunks == 2 ? CLIFF : pick(m);
        lastChunk = type;

        switch (type) {
            case ROLLS: {
                double len = rng.range(900, 1400);
                double amp = rng.range(70, 140) * (rng.chance(0.5f) ? 1 : -1);
                double x0 = roll(len, amp);
                // amp < 0 是一个鼓包，在坡顶起跳正好
                if (amp < 0) jumpArc(x0 + len * 0.46);
                else if (rng.chance(0.6f)) row(x0 + len * 0.15, 7, 55, 48);
                if (rng.chance(0.45f + 0.4f * (float) hard)) hazard(x0 + len * rng.range(0.7f, 0.85f), hard);
                break;
            }
            case KICKER: {
                double x0 = segment(260, 0, null);
                double h = rng.range(80, 120);
                // 缓缓翘起，到唇口后急落
                double x1 = segment(620, rng.range(60, 130), t -> {
                    if (t < 0.55) {
                        double u = t / 0.55;
                        return -h * u * u;
                    }
                    if (t < 0.75) return -h + (h + 40) * smooth((t - 0.55) / 0.2);
                    return 40 * (1 - smooth((t - 0.75) / 0.25));
                });
                jumpArc(x1 + 320);
                if (rng.chance(0.3f * (float) hard + 0.1f)) rock(x1 + 560, 24);
                segment(700, 0, null);
                lastHazardX = x0 + 1200;
                break;
            }
            case CABINS: {
                int houses = rng.chance(0.35f + 0.3f * (float) hard) ? 2 : 1;
                segment(200, 0, null);
                for (int k = 0; k < houses; k++) {
                    double x0 = segment(820, 0, null);
                    Entity c = new Entity(Entity.CABIN, x0 + 340, 0);
                    c.x2 = c.x + rng.range(260, 340);
                    c.r = rng.range(120, 140);
                    c.seed = rng.f();
                    list.add(c);
                    jumpArc(x0 + 110);
                    for (double bx = c.x + 150; bx < c.x2 - 20; bx += 60) {
                        bell(bx, ter.y(bx) - c.roofHeight(bx) - 52);
                    }
                    lastHazardX = c.x2;
                }
                segment(300, 0, null);
                break;
            }
            case ROPE: {
                double x0 = segment(1500, 0, t -> 50 * 0.5 * (1 - Math.cos(2 * Math.PI * t)));
                Entity f = new Entity(Entity.FLAGS, x0 + 260, 0);
                f.x2 = x0 + rng.range(1100, 1350);
                f.y = ter.y(f.x) - 112;
                f.y2 = ter.y(f.x2) - 150;
                f.seed = rng.f();
                list.add(f);
                for (double bx = f.x + 110; bx < f.x2 - 60; bx += 80) bell(bx, f.lineY(bx) - 48);
                if (rng.chance(0.5f + 0.4f * (float) hard)) rock(x0 + 700, 26);
                lastHazardX = x0 + 1300;
                break;
            }
            case ROCKS: {
                int n = 2 + (rng.chance((float) hard) ? 1 : 0);
                segment(200, 0, null);
                double x0 = segment(620 * n + 300, 0, null);
                for (int i = 0; i < n; i++) {
                    double rx = x0 + 280 + i * 620 + rng.range(-30, 60);
                    hazard(rx, hard);
                    if (rng.chance(0.65f)) jumpArc(rx - 250);
                }
                break;
            }
            case SNOWMEN: {
                double x0 = segment(1100, 0, t -> 30 * Math.sin(2 * Math.PI * t));
                int n = 3 + rng.i(3);
                for (int i = 0; i < n; i++) {
                    double sx = x0 + 240 + i * 150;
                    Entity e = new Entity(Entity.SNOWMAN, sx, ter.y(sx));
                    e.r = 26;
                    e.seed = rng.f();
                    list.add(e);
                }
                row(x0 + 260, 8, 70, 120);
                break;
            }
            case STEEP: {
                double x0 = segment(1300, rng.range(360, 560), null);
                row(x0 + 300, 8, 60, 46);
                jumpArc(x0 + 800);
                segment(400, 0, null);
                lastHazardX = x0 + 1300;
                break;
            }
            case CREVASSE: {
                segment(300, 0, null);
                double x0 = segment(520, 0, t -> -95 * t * t);
                double w = rng.range(190, 240 + (float) hard * 80);
                double drop = w * BASE + 130;
                void_(w, drop);
                // 对岸接回基准坡
                segment(900, 0, null);
                jumpArc(x0 + 480);
                lastHazardX = x0 + 520 + w + 500;
                break;
            }
            case CLIFF: {
                segment(chunks == 2 ? 200 : 360, 0, null);
                double edge = step(rng.range(130, 250));
                segment(760, 0, null);
                if (rng.chance(0.5f)) jumpArc(edge - 40);
                else fallArc(edge);
                lastHazardX = edge + 620;
                break;
            }
            case TERRACES: {
                segment(chunks == 1 ? 120 : 260, 0, null);
                int n = 3 + rng.i(2);
                double first = 0;
                for (int i = 0; i < n; i++) {
                    double edge = step(rng.range(55, 95));
                    if (i == 0) first = edge;
                    segment(rng.range(230, 320), 0, null);
                }
                // 在第一级起跳能一口气飞过好几阶
                jumpArc(first - 30);
                segment(520, 0, null);
                lastHazardX = ter.endX() - 200;
                break;
            }
            default: { // BIG_DROP：长坡翘起的大跳台，接一道深崖
                segment(200, 0, null);
                double h = rng.range(90, 130);
                segment(420, 40, t -> -h * t * t);
                double edge = step(rng.range(220, 340) - h * 0.5);
                segment(1100, rng.range(40, 100), null);
                fallArc(edge);
                if (rng.chance(0.5f)) row(edge + 800, 6, 56, 46);
                lastHazardX = edge + 850;
                break;
            }
        }

        double end = ter.endX();
        if (end > nextMountX) {
            double mx = findFree(end - 420);
            if (mx > 0) {
                int k;
                do {
                    int r = rng.i(100);
                    k = r < 30 ? Player.YAK : r < 57 ? Player.HARE : r < 82 ? Player.WOK : Player.KITE;
                } while (k == lastMount);
                if (lastMount < 0) k = Player.YAK;
                lastMount = k;
                Entity e = new Entity(Entity.MOUNT, mx, ter.y(mx));
                e.kind = k;
                e.seed = rng.f();
                list.add(e);
                nextMountX = end + rng.range(14000, 21000);
            }
        }
        if (end > nextPowerX) {
            double px = end - 200;
            if (!ter.gap(px)) {
                Entity e = new Entity(Entity.POWER, px, ter.y(px) - 130);
                int r = rng.i(100);
                e.kind = r < 42 ? Entity.MAGNET : r < 80 ? Entity.SHIELD : Entity.SOUP;
                e.seed = rng.f();
                list.add(e);
                nextPowerX = end + rng.range(8000, 13000);
            }
        }
    }

    /** 在 x 附近找一块没有东西挡着的平地放坐骑 */
    private double findFree(double x) {
        for (int k = 0; k < 8; k++) {
            double px = x - k * 90;
            boolean ok = !ter.gap(px) && !ter.gap(px - 100) && !ter.gap(px + 100) && ter.ledge(px - 160, px + 200) < 0;
            for (Entity e : list) {
                if (!ok) break;
                if (e.type == Entity.BELL || e.type == Entity.FLAGS) continue;
                if (px > e.x - 200 && px < e.right() + 160) ok = false;
            }
            if (ok) return px;
        }
        return -1;
    }

    private void hazard(double x, double hard) {
        if (x - lastHazardX < 520 - 80 * hard) return;
        if (rng.chance(0.68f)) rock(x, rng.range(22, 26 + (float) hard * 6));
        else {
            Entity e = new Entity(Entity.STUMP, x, ter.y(x));
            e.r = 24;
            e.seed = rng.f();
            list.add(e);
            lastHazardX = x;
        }
    }

    private void rock(double x, double r) {
        if (ter.gap(x)) return;
        Entity e = new Entity(Entity.ROCK, x, ter.y(x));
        e.r = (float) r;
        e.seed = rng.f();
        list.add(e);
        lastHazardX = x;
    }

    private void bell(double x, double y) {
        Entity e = new Entity(Entity.BELL, x, y);
        e.r = 14;
        e.seed = (float) (x * 0.013);
        list.add(e);
    }

    /** 贴着地面的一串铃铛 */
    private void row(double x, int n, double step, double height) {
        for (int i = 0; i < n; i++) {
            double bx = x + i * step;
            bell(bx, ter.y(bx) - height);
        }
    }
}
