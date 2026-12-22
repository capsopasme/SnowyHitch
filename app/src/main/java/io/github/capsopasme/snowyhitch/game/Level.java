package io.github.capsopasme.snowyhitch.game;

import java.util.ArrayList;

/**
 * 关卡生成：把一段段地形（缓坡、跳台、陡坡、冰裂缝……）接在一起，顺手摆放物件。
 * 每段首尾的坡度都等于基准坡度，所以接缝永远是平滑的。
 */
final class Level {
    static final double BASE = 0.27; // 基准下坡
    static final double UNITS_PER_M = 40;

    private final Terrain ter;
    private final ArrayList<Entity> list;
    private final Rng rng;

    private double nextMountX, nextPowerX, lastHazardX;
    private int lastChunk = -1;
    private int lastMount = -1;
    private int chunks;

    Level(Terrain ter, ArrayList<Entity> list, Rng rng) {
        this.ter = ter;
        this.list = list;
        this.rng = rng;
    }

    void reset() {
        ter.reset();
        list.clear();
        lastChunk = -1;
        lastMount = -1;
        chunks = 0;
        nextMountX = 2600;
        nextPowerX = 9000;
        lastHazardX = 2800; // 开局先给一段安全距离
        // 出发台：先平一点，再进入下坡
        double y = 0;
        for (double x = 0; x <= 1600; x += Terrain.DX) {
            double s = x < 500 ? 0.08 : x < 900 ? 0.08 + (BASE - 0.08) * smooth((x - 500) / 400) : BASE;
            ter.push(y, false);
            y += s * Terrain.DX;
        }
        arc(1750, 6, 56, 60);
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

    private void chunk() {
        chunks++;
        double m = meters();
        double hard = Math.min(1, m / 3000);
        int type;
        do {
            int roll = rng.i(100);
            if (roll < 24) type = 0;          // 起伏
            else if (roll < 40) type = 1;     // 跳台
            else if (roll < 52) type = 2;     // 小木屋
            else if (roll < 63) type = 3;     // 彩旗索
            else if (roll < 76) type = 4;     // 乱石
            else if (roll < 85) type = 5;     // 雪人阵
            else if (roll < 92) type = 6;     // 陡坡
            else type = 7;                    // 冰裂缝
        } while (type == lastChunk || (type == 7 && m < 450) || (type == 2 && chunks < 3));
        lastChunk = type;

        switch (type) {
            case 0: {
                double len = rng.range(800, 1300);
                double amp = rng.range(40, 90) * (rng.chance(0.5f) ? 1 : -1);
                double x0 = roll(len, amp);
                if (rng.chance(0.55f + 0.4f * (float) hard)) hazard(x0 + len * rng.range(0.55f, 0.8f), hard);
                if (rng.chance((float) hard * 0.6f)) hazard(x0 + len * 0.22f, hard);
                if (rng.chance(0.6f)) row(x0 + len * 0.15, 7, 55, 48);
                break;
            }
            case 1: {
                double x0 = segment(260, 0, null);
                double h = rng.range(70, 105);
                // 缓缓翘起，到唇口后急落
                double x1 = segment(620, rng.range(30, 90), t -> {
                    if (t < 0.55) {
                        double u = t / 0.55;
                        return -h * u * u;
                    }
                    if (t < 0.75) return -h + (h + 40) * smooth((t - 0.55) / 0.2);
                    return 40 * (1 - smooth((t - 0.75) / 0.25));
                });
                arc(x1 + 330, 9, 58, 150);
                if (rng.chance(0.35f * (float) hard + 0.15f)) rock(x1 + 450, 24);
                segment(600, 0, null);
                lastHazardX = x0 + 1100;
                break;
            }
            case 2: {
                int houses = rng.chance(0.35f + 0.3f * (float) hard) ? 2 : 1;
                segment(200, 0, null);
                for (int k = 0; k < houses; k++) {
                    double x0 = segment(820, 0, null);
                    Entity c = new Entity(Entity.CABIN, x0 + 340, 0);
                    c.x2 = c.x + rng.range(260, 340);
                    c.r = rng.range(120, 140);
                    c.seed = rng.f();
                    list.add(c);
                    arc(x0 + 160, 4, 55, 130);
                    for (double bx = c.x + 40; bx < c.x2 - 20; bx += 60) {
                        bell(bx, ter.y(bx) - c.roofHeight(bx) - 52);
                    }
                    lastHazardX = c.x2;
                }
                segment(300, 0, null);
                break;
            }
            case 3: {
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
            case 4: {
                int n = 2 + (rng.chance((float) hard) ? 1 : 0);
                segment(200, 0, null);
                double x0 = segment(560 * n + 300, 0, null);
                for (int i = 0; i < n; i++) {
                    double rx = x0 + 200 + i * 560 + rng.range(-40, 80);
                    hazard(rx, hard);
                    if (rng.chance(0.5f)) arc(rx - 130, 6, 52, 96);
                }
                break;
            }
            case 5: {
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
            case 6: {
                double x0 = segment(1300, rng.range(260, 420), null);
                row(x0 + 300, 12, 60, 46);
                segment(400, 0, null);
                lastHazardX = x0 + 1300;
                break;
            }
            default: {
                segment(300, 0, null);
                double x0 = segment(520, 0, t -> -95 * t * t);
                double lipY = ter.endY();
                double w = rng.range(190, 240 + (float) hard * 80);
                double drop = w * BASE + 130;
                void_(w, drop);
                // 对岸接回基准坡
                segment(900, 0, null);
                arc(x0 + 470, 8, (float) ((w + 120) / 7), 130);
                lastHazardX = x0 + 520 + w + 500;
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
            boolean ok = !ter.gap(px) && !ter.gap(px - 100) && !ter.gap(px + 100);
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

    /** 拱形铃铛串，引导起跳 */
    private void arc(double x, int n, double step, double height) {
        for (int i = 0; i < n; i++) {
            double bx = x + i * step;
            bell(bx, ter.y(bx) - 44 - height * Math.sin(Math.PI * i / (n - 1.0)));
        }
    }
}
