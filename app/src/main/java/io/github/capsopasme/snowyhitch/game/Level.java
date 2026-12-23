package io.github.capsopasme.snowyhitch.game;

import java.util.ArrayList;

/**
 * 关卡生成：把一段段地形（缓坡、断崖、连阶、裂缝、浮板……）接在一起，按“反应距离”摆放敌人和障碍。
 * 每段首尾的坡度都等于基准坡度，所以接缝永远是平滑的；地面落差只向下，往上走靠屋顶和浮板。
 */
final class Level {
    static final double BASE = 0.10; // 基准下坡：只是微微向下，方便看清前面
    static final double UNITS_PER_M = 40;

    private final Terrain ter;
    private final ArrayList<Entity> list;
    private final Rng rng;

    private double nextMountX, nextPowerX;
    private double busy;             // 到这个 x 为止已经安排了东西
    private int lastChunk = -1, lastLast = -1, lastMount = -1, chunks;

    Level(Terrain ter, ArrayList<Entity> list, Rng rng) {
        this.ter = ter;
        this.list = list;
        this.rng = rng;
    }

    void reset() {
        ter.reset();
        list.clear();
        lastChunk = lastLast = lastMount = -1;
        chunks = 0;
        nextMountX = 7000;
        nextPowerX = 9000;
        busy = 0;
        double y = 0;
        for (double x = 0; x <= 1300; x += Terrain.DX) {
            ter.push(y, false);
            y += (x < 500 ? 0.03 : 0.03 + (BASE - 0.03) * smooth((x - 500) / 400)) * Terrain.DX;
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

    private void hole(double len, double drop) {
        double y0 = ter.endY();
        int n = (int) Math.round(len / Terrain.DX);
        for (int i = 1; i <= n; i++) ter.push(y0 + drop * i / n, true);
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

    private static final int MEET = 0, SQUAD = 1, WALLS = 2, CABINS = 3, ROPE = 4, THROWERS = 5, HILL = 6, GAP = 7,
            CLIFF = 8, TERRACES = 9, ISLES = 10, PENCILS = 11, CRABS = 12, MIXED = 13;
    private static final int[] WEIGHT = {12, 10, 13, 8, 7, 8, 7, 9, 6, 6, 9, 7, 7, 14};
    /** 每种段落最早出现的里程 */
    private static final int[] FROM = {0, 60, 40, 100, 150, 130, 80, 60, 40, 60, 220, 180, 260, 150};

    private int pick(double m) {
        int type;
        do {
            int sum = 0;
            for (int w : WEIGHT) sum += w;
            int roll = rng.i(sum);
            for (type = 0; type < WEIGHT.length - 1 && roll >= WEIGHT[type]; type++) roll -= WEIGHT[type];
        } while (type == lastChunk || type == lastLast || m < FROM[type]);
        return type;
    }

    /** 开场顺序：石头（跳）和橡皮墩（斩）→ 画纸（铲）→ 混着来 → 落差 → 裂缝，都用实物教，不出文字 */
    private static final int[] INTRO = {-1, WALLS, MEET, CLIFF, GAP};

    private void chunk() {
        chunks++;
        double m = meters();
        double v = World.pace(m);
        double hard = Math.min(1, m / 2600);
        double sp = v * (0.98 - 0.26 * hard); // 两个威胁之间的间距：约 1 秒，后期 0.72 秒
        int type = chunks <= INTRO.length ? INTRO[chunks - 1] : pick(m);
        lastLast = lastChunk;
        lastChunk = type;

        switch (type) {
            case -1: {
                double x0 = segment(1500, 0, null);
                rock(x0 + 420, 24);
                foe(Entity.ERASER, x0 + 1150);
                break;
            }
            case MEET: {
                int n = 2 + rng.i(2);
                double x0 = segment(260 + n * sp, 0, wave(16));
                for (int i = 0; i < n; i++) foe(i % 2 == 0 ? Entity.ERASER : m > 90 && rng.chance(0.5f) ? Entity.PIN : Entity.PLANE, x0 + 260 + i * sp);
                break;
            }
            case SQUAD: { // 一串敌人，适合连斩
                int n = 3 + rng.i(3);
                double gap = v * 0.42;
                double x0 = segment(420 + n * gap + sp * 0.6, 0, wave(20));
                int kind = rng.chance(0.55f) ? Entity.ERASER : Entity.PLANE;
                for (int i = 0; i < n; i++) foe(kind, x0 + 380 + i * gap);
                break;
            }
            case WALLS: { // 跳、铲交替
                int n = chunks <= 3 ? 1 : 3 + rng.i(2);
                double x0 = segment(320 + n * sp, 0, null);
                boolean low = chunks > 3 && rng.chance(0.5f);
                for (int i = 0; i < n; i++, low = rng.chance(0.75f) ? !low : low) {
                    double x = x0 + 320 + i * sp;
                    if (low) {
                        if (rng.chance(0.6f)) rock(x, rng.range(22, 27));
                        else stump(x);
                    } else {
                        sheet(x);
                    }
                }
                break;
            }
            case CABINS: {
                segment(200, 0, null);
                int houses = rng.chance(0.4f + 0.3f * (float) hard) ? 2 : 1;
                for (int k = 0; k < houses; k++) {
                    double w = rng.range(300, 380) + v * 0.12;
                    double x0 = segment(320 + w + sp * 0.75, 0, null);
                    Entity c = new Entity(Entity.CABIN, x0 + 320, 0);
                    c.x2 = c.x + w;
                    c.r = rng.range(118, 136);
                    c.seed = rng.f();
                    list.add(c);
                    if (rng.chance(0.5f)) {
                        Entity e = foe(Entity.PLANE, c.x + w * 0.75);
                        if (e != null) e.home = 190;
                    }
                    if (rng.chance(0.4f)) foe(Entity.ERASER, c.x + w + sp * 0.5);
                }
                break;
            }
            case ROPE: {
                segment(260, 0, null);
                double edge = ter.endX();
                double w = v * (1.7 + 0.5 * rng.f());
                Entity f = new Entity(Entity.FLAGS, edge - 190, 0);
                f.y = ter.y(f.x) - 108;
                boolean chasm = m > 260 && rng.chance(0.55f);
                if (chasm) hole(w, w * BASE + 60);
                else segment(w, 60, null);
                double end = ter.endX();
                segment(520, 0, null);
                f.x2 = end + 60;
                f.y2 = ter.y(end + 60) - 150;
                f.seed = rng.f();
                list.add(f);
                if (chasm) stairs(edge, w); // 没抓住绳子也还有板可踩
                else {
                    for (double x = edge + 260; x < end - 100; x += v * 0.6) foe(rng.chance(0.5f) ? Entity.PIN : Entity.ERASER, x);
                }
                break;
            }
            case THROWERS: {
                int n = 1 + (rng.chance((float) hard * 0.8f) ? 1 : 0);
                double x0 = segment(900 + n * sp * 1.2, 0, wave(14));
                for (int i = 0; i < n; i++) foe(Entity.SNOWMAN, x0 + 900 + i * sp * 1.2);
                break;
            }
            case HILL: { // 长下坡，图钉球迎面滚上来
                double x0 = segment(1300, rng.range(180, 300), null);
                int n = 2 + rng.i(2);
                for (int i = 0; i < n; i++) foe(Entity.PIN, x0 + 520 + i * v * 0.62);
                segment(260, 0, null);
                break;
            }
            case GAP: {
                segment(360, 0, null);
                double w = v * (chunks <= INTRO.length ? 0.34 : rng.range(0.40f, 0.56f));
                hole(w, w * BASE + 46);
                segment(sp * 0.9, 0, null);
                if (m > 420 && rng.chance(0.45f)) { // 连着来一道宽的，得二段跳
                    w = v * rng.range(0.80f, 0.98f);
                    hole(w, w * BASE + 60);
                    segment(sp * 0.9, 0, null);
                }
                break;
            }
            case CLIFF: {
                double x0 = segment(420, 0, null);
                double edge = step(rng.range(120, 220));
                segment(700, 0, null);
                if (chunks > INTRO.length && rng.chance(0.6f)) foe(Entity.ERASER, edge + 460);
                break;
            }
            case TERRACES: {
                segment(240, 0, null);
                int n = 3 + rng.i(2);
                for (int i = 0; i < n; i++) {
                    double edge = step(rng.range(55, 90));
                    double len = rng.range(300, 420);
                    segment(len, 0, null);
                    if (i % 2 == 1 || rng.chance((float) hard * 0.4f)) foe(rng.chance(0.6f) ? Entity.ERASER : Entity.PLANE, edge + len * 0.7);
                }
                segment(300, 0, null);
                break;
            }
            case ISLES: {
                segment(320, 0, null);
                double edge = ter.endX();
                int n = 2 + rng.i(3);
                double hop = v * 0.42, len = v * (0.52 + 0.14 * rng.f());
                double w = n * (hop + len) + hop;
                hole(w, w * BASE + 30);
                double end = ter.endX();
                double y0 = ter.y(edge - 5), y1 = ter.y(end + 5);
                for (int i = 0; i < n; i++) {
                    double x = edge + hop + i * (hop + len);
                    double q = (i + 0.7) / (n + 0.4);
                    double y = y0 + (y1 - y0) * q - rng.range(6, 46);
                    int kind = rng.chance(0.25f + 0.2f * (float) hard) ? Entity.CRUMBLE : m > 500 && rng.chance(0.3f) ? Entity.LIFT : Entity.SOLID;
                    plat(x, len, y, kind);
                    if (kind == Entity.SOLID && rng.chance(0.35f)) {
                        Entity e = foe(Entity.PLANE, x + len * 0.6);
                        if (e != null) e.home = ter.y(x + len * 0.6) - y + 84;
                    }
                }
                segment(sp, 0, null);
                break;
            }
            case PENCILS: { // 铅笔齐射，高低交替
                int n = 2 + rng.i(2 + (int) (hard * 2));
                double gap = v * (0.95 - 0.2 * hard);
                double x0 = segment(700 + n * gap, 0, null);
                boolean low = rng.chance(0.5f);
                for (int i = 0; i < n; i++, low = rng.chance(0.7f) ? !low : low) {
                    Entity e = foe(Entity.PENCIL, x0 + 1250 + i * gap);
                    if (e != null) e.home = low ? 22 : 74;
                }
                break;
            }
            case CRABS: {
                int n = 1 + rng.i(2);
                double x0 = segment(420 + n * sp * 1.3, 0, null);
                for (int i = 0; i < n; i++) {
                    foe(Entity.CRAB, x0 + 420 + i * sp * 1.3);
                    if (rng.chance(0.4f)) foe(Entity.PLANE, x0 + 420 + (i + 0.55) * sp * 1.3);
                }
                break;
            }
            default: { // MIXED
                int n = 3 + rng.i(3);
                double x0 = segment(320 + n * sp, 0, wave(18));
                for (int i = 0; i < n; i++) {
                    double x = x0 + 320 + i * sp;
                    int r = rng.i(100);
                    if (r < 18) rock(x, rng.range(22, 27));
                    else if (r < 36) sheet(x);
                    else if (r < 58) foe(Entity.ERASER, x);
                    else if (r < 74) foe(Entity.PLANE, x);
                    else if (r < 88 || m < 260) foe(Entity.PIN, x);
                    else foe(Entity.CRAB, x);
                }
                break;
            }
        }
        busy = Math.max(busy, ter.endX() - 200);
        extras();
    }

    private Profile wave(double amp) {
        double a = rng.chance(0.5f) ? amp : -amp;
        return t -> a * Math.sin(2 * Math.PI * t) * Math.sin(Math.PI * t);
    }

    private void extras() {
        double end = ter.endX();
        if (end > nextMountX) {
            segment(360, 0, null);
            int k;
            do {
                int r = rng.i(100);
                k = r < 28 ? Player.YAK : r < 54 ? Player.HARE : r < 78 ? Player.WOK : Player.KITE;
            } while (k == lastMount);
            if (lastMount < 0) k = Player.YAK;
            lastMount = k;
            Entity e = new Entity(Entity.MOUNT, end + 160, ter.y(end + 160));
            e.kind = k;
            e.seed = rng.f();
            list.add(e);
            nextMountX = ter.endX() + rng.range(17000, 25000);
        } else if (end > nextPowerX) {
            segment(260, 0, null);
            Entity e = new Entity(Entity.POWER, end + 120, ter.y(end + 120) - 120);
            int r = rng.i(100);
            e.kind = r < 40 ? Entity.HEART : r < 75 ? Entity.SHIELD : Entity.SOUP;
            e.seed = rng.f();
            list.add(e);
            nextPowerX = ter.endX() + rng.range(9000, 14000);
        }
    }

    private void stairs(double edge, double w) {
        double hop = w / 4.4;
        for (int i = 0; i < 3; i++) {
            double x = edge + hop * (0.72 + i * 1.32);
            plat(x, hop * 0.86, ter.y(x) + 26, Entity.SOLID);
        }
    }

    private Entity plat(double x, double len, double y, int kind) {
        Entity e = new Entity(Entity.PLAT, x, y);
        e.x2 = x + len;
        e.home = y;
        e.kind = kind;
        e.seed = rng.f();
        list.add(e);
        return e;
    }

    private Entity foe(int type, double x) {
        Entity e = new Entity(type, x, ter.y(x));
        e.seed = rng.f();
        if (type == Entity.PLANE) {
            e.home = rng.chance(0.7f) ? 72 : 100;
            e.y -= e.home;
        } else if (type == Entity.CRAB) {
            e.hp = 2;
        } else if (type == Entity.SNOWMAN) {
            e.t = 0.6f; // 一进视野很快就扔第一个
        }
        list.add(e);
        return e;
    }

    private void rock(double x, double r) {
        if (ter.gap(x)) return;
        Entity e = new Entity(Entity.ROCK, x, ter.y(x));
        e.r = (float) r;
        e.seed = rng.f();
        list.add(e);
    }

    private void stump(double x) {
        Entity e = new Entity(Entity.STUMP, x, ter.y(x));
        e.r = 25;
        e.seed = rng.f();
        list.add(e);
    }

    private void sheet(double x) {
        Entity e = new Entity(Entity.SHEET, x, ter.y(x));
        e.seed = rng.f();
        list.add(e);
    }
}
