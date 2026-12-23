package io.github.capsopasme.snowyhitch.game;

import java.util.ArrayList;

/** 一局游戏的全部状态与规则。不依赖任何安卓类，可以直接在电脑上跑。 */
public final class World {
    public static final double G = 1500;
    public static final double UPM = Level.UNITS_PER_M;
    /** 主角身体中心离脚底的高度，拾取判定和铃铛轨迹都以它为准 */
    static final double CENTER = 44;

    public static final int E_JUMP = 0, E_LAND = 1, E_PERFECT = 2, E_FLIP = 3, E_BELL = 4, E_CRASH = 5,
            E_SMASH = 6, E_MOUNT = 7, E_DISMOUNT = 8, E_BOOST = 9, E_STOMP = 10, E_OVER = 11, E_SHIELD = 12,
            E_POWER = 13, E_MISSION = 14, E_GRIND = 15, E_AIRJUMP = 16;

    public interface Listener {
        void event(int e, int arg);
    }

    private static final double FLIP_SPEED = 9.3, FLIP_ACC = 95, FLIP_STOP = 120;
    private static final double TAU = Math.PI * 2;

    public final Terrain ter = new Terrain();
    public final ArrayList<Entity> ents = new ArrayList<>();
    public final Player p = new Player();
    public final Fx fx = new Fx();
    private final Rng rng = new Rng(1);
    private final Level level;
    private final ArrayList<double[]> arcs = new ArrayList<>();
    private static final double ARC_AHEAD = 1900, BELL_GAP = 62;
    public final Missions missions;
    private Listener listener;

    // 雪崩
    public double ax, av;

    public boolean running, over;
    public boolean fellInCrevasse;
    public double time, startX;
    public int bells, flips, perfects, snowmen, smashed, boosts, crevasses, roofs, stomps, kindsMask;
    private double grindTime;
    private final double[] rideDist = new double[5];
    public int trickScore;
    public float meter, boost, magnet;
    public boolean shield;
    public float shake;
    public float overT;
    private int bellChain;
    private float bellChainT;
    private float sprayAcc;
    private boolean overGap;

    // 刚离开的坐骑（画它跑走）
    public int departKind;
    public double departX, departY;
    public float departT = 9;

    private boolean holding;
    private float holdT, buffer;

    public World(Store store, Listener l) {
        missions = new Missions(store);
        listener = l;
        level = new Level(ter, ents, arcs, rng);
        reset(1);
    }

    public void reset(long seed) {
        rng.seed(seed);
        level.reset();
        p.reset();
        level.ensure(6000);
        p.y = ter.y(p.x);
        p.ang = ter.angle(p.x);
        fx.reset();
        running = over = fellInCrevasse = false;
        time = 0;
        startX = p.x;
        ax = p.x - 1400;
        av = 0;
        bells = flips = perfects = snowmen = smashed = boosts = crevasses = roofs = stomps = kindsMask = 0;
        grindTime = 0;
        java.util.Arrays.fill(rideDist, 0);
        trickScore = 0;
        meter = boost = magnet = 0;
        shield = false;
        shake = overT = 0;
        bellChain = 0;
        bellChainT = 0;
        departT = 9;
        holding = false;
        holdT = buffer = 0;
        overGap = false;
        live.clear();
        refit = 0;
        arcEnd = 0;
        placeArcs();
    }

    public void start() {
        running = true;
        p.speed = 380;
        missions.startRun();
    }

    public int meters() {
        return (int) ((p.x - startX) / UPM);
    }

    public int score() {
        return (meters() + trickScore) * missions.multiplier();
    }

    private void emit(int e, int arg) {
        if (listener != null) listener.event(e, arg);
    }

    // ---------------------------------------------------------------- 输入

    public void press() {
        holding = true;
        holdT = 0;
        buffer = 0.13f;
        if (!running || over || p.tumble > 0 || p.mount == Player.KITE) return;
        if (p.grounded || p.line != null || p.sinceGround < 0.1) {
            jump();
        } else if (p.mount == Player.HARE && p.airJumps > 0) {
            p.airJumps--;
            p.vy = -640;
            p.softLanding = false;
            fx.burst(Fx.PUFF, p.x, p.y, 7, 120, 0, 0.4f, 8, 0xFFFFFFFF, (float) p.vx * 0.5f);
            emit(E_AIRJUMP, p.airJumps);
        }
    }

    public void release() {
        holding = false;
    }

    public boolean isHolding() {
        return holding;
    }

    private void jump() {
        double j = jumpPower();
        if (p.grounded) {
            double th = Math.atan(surfaceSlope(p.x));
            p.vx = p.speed * Math.cos(th);
            p.vy = Math.min(p.speed * Math.sin(th), 150) - j;
        } else if (p.line != null) {
            p.vy = -j * 0.95;
        } else {
            p.vy = Math.min(p.vy, 0) - j * 0.92;
        }
        leaveGround();
        p.sinceGround = 10;
        buffer = 0;
        fx.burst(Fx.SNOW, p.x, p.y, 9, 190, 120, 0.45f, 4.5f, 0xFFFFFFFF, (float) p.vx * 0.4f);
        emit(E_JUMP, p.mount);
    }

    private void leaveGround() {
        p.grounded = false;
        p.roof = null;
        p.line = null;
        p.airTime = 0;
        p.spun = 0;
        p.angVel = 0;
    }

    // ---------------------------------------------------------------- 主步进

    public void step(float dt) {
        time += dt;
        fx.update(dt);
        shake = Math.max(0, shake - dt * 2.6f);
        departT += dt;
        p.stride += dt * (float) (4 + p.speed / 90);
        if (p.squash > 0) p.squash = Math.max(0, p.squash - dt * 5);
        if (!running) return;
        if (over) {
            overT += dt;
            av = Math.max(380, av * (1 - 0.8f * dt));
            if (ax < p.x + 2200) ax += av * dt;
            if (fellInCrevasse && overT < 1.2f) {
                p.vy += G * dt;
                p.y += p.vy * dt;
                p.x += p.vx * dt;
                p.vx *= Math.exp(-5 * dt);
            }
            return;
        }
        if (holding) holdT += dt;
        buffer -= dt;
        if (p.tumble > 0) p.tumble -= dt;
        if (p.slowT > 0) p.slowT -= dt;
        if (p.invuln > 0) p.invuln -= dt;
        if (magnet > 0) magnet -= dt;
        if (bellChainT > 0) {
            bellChainT -= dt;
            if (bellChainT <= 0) bellChain = 0;
        }
        if (boost > 0) {
            boost -= dt;
            if (boost <= 0) {
                boost = 0;
                p.invuln = Math.max(p.invuln, 1.2f);
            }
        }

        double beforeX = p.x;
        if (p.mount == Player.KITE) stepKite(dt);
        else if (p.line != null) stepLine(dt);
        else if (p.grounded) stepGround(dt);
        else stepAir(dt);
        if (over) return;

        if (p.mount != Player.NONE) {
            rideDist[p.mount] += p.x - beforeX;
            p.mountT -= dt;
            if (p.mountT <= 0) {
                fx.label(Player.MOUNT_NAMES[p.mount] + " 到站啦", 0xFFFFFFFF, 26);
                loseMount();
            }
        }

        level.ensure(p.x + 6000);
        placeArcs();
        steerArcs(dt);
        interact(dt);
        stepAvalanche(dt);
        prune();
        reportMissions();

        if (meter >= 1 && boost <= 0 && p.tumble <= 0) startBoost();
        else if (boost <= 0) meter = Math.max(0, meter - dt * 0.012f);

        // 身后扬雪
        boolean onSnow = p.grounded && p.mount != Player.KITE;
        if (onSnow && p.speed > 260) {
            sprayAcc += dt * (float) (30 + p.speed / 14);
            while (sprayAcc >= 1) {
                sprayAcc -= 1;
                if (p.mount == Player.WOK) {
                    fx.add(Fx.SPARK, p.x - 34, p.y - 4, (float) p.speed * rng.range(0.3f, 0.7f),
                            -rng.range(40, 330), rng.range(0.15f, 0.4f), rng.range(2, 4),
                            rng.chance(0.5f) ? 0xFFFFD36B : 0xFFFF9140);
                } else {
                    fx.spray(p.x, p.y, p.speed);
                }
            }
        }
        if (boost > 0) {
            fx.add(Fx.GOLD, p.x - rng.range(10, 60), p.y - rng.range(5, 65), (float) p.speed * 0.2f,
                    rng.range(-40, 40), rng.range(0.3f, 0.6f), rng.range(2.5f, 5.5f),
                    rng.chance(0.5f) ? 0xFFFFE27A : 0xFFFFB347);
        }
    }

    private double surfaceY(double x) {
        double y = ter.y(x);
        Entity c = p.roof;
        if (c != null && !c.dead && x >= c.x && x <= c.x2) y -= c.roofHeight(x);
        return y;
    }

    private double surfaceSlope(double x) {
        double s = ter.slope(x);
        Entity c = p.roof;
        if (c != null && !c.dead && x >= c.x && x <= c.x2) {
            double k = (c.r - Entity.CABIN_EAVE) / ((c.x2 - c.x) * 0.5);
            s += x < (c.x + c.x2) * 0.5 ? -k : k;
        }
        return s;
    }

    private double jumpPower() {
        return p.mount == Player.YAK ? 580 : p.mount == Player.HARE ? 770 : 670;
    }

    private double gravityScale() {
        return p.mount == Player.HARE ? 0.93 : p.mount == Player.YAK ? 1.06 : 1;
    }

    /** 顶点附近稍稍滞空，下落时更干脆 */
    private static double apexScale(double vy) {
        return Math.abs(vy) < 150 ? 0.72 : vy > 0 ? 1.07 : 1;
    }

    private double cruiseSpeed() {
        switch (p.mount) {
            case Player.YAK:
                return 640;
            case Player.HARE:
                return 660;
            case Player.WOK:
                return 940;
            default:
                return 560;
        }
    }

    private double minSpeed() {
        if (boost > 0) return 1380;
        return p.tumble > 0 ? 330 : cruiseSpeed();
    }

    private double maxSpeed() {
        if (boost > 0) return 1650;
        return p.mount == Player.WOK ? 1700 : 1420;
    }

    /** 贴地一小步后的速度（沿坡面） */
    private double slide(double s, double th, double dt, double min, double max, boolean boosting) {
        double k = p.mount == Player.WOK ? 1.9e-4 : 3.3e-4;
        s += (G * Math.sin(th) * 0.62 - k * s * s) * dt;
        if (p.slowT > 0) s += (p.slowTo - s) * (1 - Math.exp(-11 * dt)); // 摔倒：急促但连续地掉速
        else if (s < min) s = Math.min(min, s + (boosting ? 1700 : 420) * dt);
        if (s > max) s -= (s - max) * Math.min(1, 2.5 * dt); // 冲刺结束后慢慢收回来
        return s;
    }

    // ---------------------------------------------------------------- 铃铛轨迹

    /** 一串沿跳跃轨迹排列的铃铛。起点之前会跟着当前速度、坐骑微调，一旦起跳就定住 */
    private static final class Arc {
        double x0;
        boolean jump;
        Entity[] bells;
        double[] tx, ty;
    }

    private final ArrayList<Arc> live = new ArrayList<>();
    private static final int PATH = 480;
    private final double[] pathX = new double[PATH], pathY = new double[PATH], pathD = new double[PATH];
    private float refit;
    private double arcEnd;

    private void placeArcs() {
        while (!arcs.isEmpty() && arcs.get(0)[0] - p.x < ARC_AHEAD) {
            double[] a = arcs.remove(0);
            // 上一串还没走完就不叠新的，免得两条线缠在一起
            if (a[0] > p.x + 120 && a[0] > arcEnd + 60 && p.mount != Player.KITE) scatter(a[0], a[1] > 0);
        }
    }

    private void steerArcs(float dt) {
        refit -= dt;
        boolean due = refit <= 0;
        if (due) refit = 0.08f;
        double ease = 1 - Math.exp(-9 * dt);
        for (int i = live.size() - 1; i >= 0; i--) {
            Arc a = live.get(i);
            if (p.x >= a.x0 - 16 || p.mount == Player.KITE) {
                live.remove(i);
                continue;
            }
            // 正在被磁石吸的弧线别再拽回去
            if ((magnet > 0 || boost > 0) && a.x0 - p.x < 420) continue;
            if (due) {
                int n = path(a.x0, a.jump);
                layout(a, n);
            }
            for (int k = 0; k < a.bells.length; k++) {
                Entity e = a.bells[k];
                if (e.dead) continue;
                e.x += (a.tx[k] - e.x) * ease;
                e.y += (a.ty[k] - e.y) * ease;
            }
        }
    }

    /**
     * 按主角此刻的状态推算滑到 x0 时的速度，再从那里起跳（或直接冲出断崖），把身体中心走过的路线
     * 记进 pathX/pathY。和实际运动用的是同一套公式。返回点数。
     */
    private int path(double x0, boolean jump) {
        double dt = 1.0 / 120;
        double x = p.x, s = p.grounded ? Math.max(p.speed, cruiseSpeed() * 0.85) : Math.max(p.vx, cruiseSpeed());
        double left = boost;
        double takeoff = jump ? x0 : x0 - 2;
        for (int i = 0; i < 960 && x < takeoff; i++) {
            double th = Math.atan(ter.slope(x));
            boolean b = left > 0;
            s = slide(s, th, dt, b ? 1380 : cruiseSpeed(), b ? 1650 : p.mount == Player.WOK ? 1700 : 1420, b);
            x += s * Math.cos(th) * dt;
            left -= dt;
        }
        x = takeoff;
        double th = Math.atan(ter.slope(x));
        double y = ter.y(x), vx = s * Math.cos(th), vy = s * Math.sin(th);
        if (jump) vy = Math.min(vy, 150) - jumpPower();
        pathX[0] = x;
        pathY[0] = y - CENTER;
        pathD[0] = 0;
        int n = 1;
        while (n < PATH) {
            vy = Math.min(vy + G * gravityScale() * apexScale(vy) * dt, 2100);
            if (left > 0) vx = approach(vx, 1400, 1100 * dt);
            else if (vx < 420) vx = approach(vx, 420, 400 * dt);
            left -= dt;
            x += vx * dt;
            y += vy * dt;
            if (!ter.gap(x) && y >= ter.y(x)) break;
            if (vy > 0 && onRoof(x, y)) break;
            pathX[n] = x;
            pathY[n] = y - CENTER;
            pathD[n] = pathD[n - 1] + Math.hypot(x - pathX[n - 1], pathY[n] - pathY[n - 1]);
            n++;
        }
        return n;
    }

    /** 把一串铃铛均匀铺到当前路线上 */
    private void layout(Arc a, int n) {
        int count = a.bells.length;
        double total = pathD[n - 1];
        double start = Math.min(a.jump ? 34 : BELL_GAP, total);
        double gap = Math.max(0, Math.min(BELL_GAP * 1.35, (total - 30 - start) / (count - 1)));
        int j = 1;
        for (int k = 0; k < count; k++) {
            double d = Math.min(total, start + k * gap);
            while (j < n - 1 && pathD[j] < d) j++;
            int i = Math.max(0, j - 1);
            double span = pathD[j] - pathD[i];
            double q = span < 1e-6 ? 0 : Math.max(0, Math.min(1, (d - pathD[i]) / span));
            a.tx[k] = pathX[i] + (pathX[j] - pathX[i]) * q;
            a.ty[k] = pathY[i] + (pathY[j] - pathY[i]) * q;
        }
    }

    /** 沿起跳点 x0 的轨迹撒一串铃铛，返回个数。照着第一个铃铛起跳就能一路吃下去 */
    public int scatter(double x0, boolean jump) {
        int n = path(x0, jump);
        double total = pathD[n - 1];
        int count = (int) ((total - 30 - (jump ? 34 : BELL_GAP)) / BELL_GAP) + 1;
        if (total < 260 || count < 4) return 0;
        Arc a = new Arc();
        a.x0 = x0;
        a.jump = jump;
        a.bells = new Entity[Math.min(13, count)];
        a.tx = new double[a.bells.length];
        a.ty = new double[a.bells.length];
        layout(a, n);
        for (int k = 0; k < a.bells.length; k++) {
            Entity e = new Entity(Entity.BELL, a.tx[k], a.ty[k]);
            e.r = 14;
            e.seed = (float) (x0 * 0.013 + k * 0.5);
            a.bells[k] = e;
            ents.add(e);
        }
        live.add(a);
        arcEnd = pathX[n - 1];
        return a.bells.length;
    }

    /** 清掉所有还没走到的弧线（摆场景、写测试用） */
    public void clearArcs() {
        arcs.clear();
        live.clear();
        arcEnd = 0;
    }

    private boolean onRoof(double x, double y) {
        for (int i = 0; i < ents.size(); i++) {
            Entity c = ents.get(i);
            if (c.type == Entity.CABIN && !c.dead && x >= c.x && x <= c.x2 && y >= ter.y(x) - c.roofHeight(x)) {
                return true;
            }
        }
        return false;
    }

    private void stepGround(float dt) {
        double th = Math.atan(surfaceSlope(p.x));
        double s = slide(p.speed, th, dt, minSpeed(), maxSpeed(), boost > 0);
        p.speed = s;
        double nx = p.x + s * Math.cos(th) * dt;
        double vy = s * Math.sin(th);
        double predicted = p.y + vy * dt + 0.5 * G * dt * dt;
        double ground = surfaceY(nx);
        boolean open = ter.gap(nx) && p.roof == null;
        if (open || ground > predicted + 0.03) {
            p.vx = s * Math.cos(th);
            p.vy = vy + G * dt;
            p.x = nx;
            p.y = predicted;
            leaveGround();
            p.sinceGround = 0;
            return;
        }
        p.x = nx;
        p.y = ground;
        p.vx = s * Math.cos(th);
        p.vy = vy;
        p.sinceGround = 0;
        // 摔倒时的翻滚只是动画（见 Rig），这里的朝向始终贴着坡面
        double blend = 1 - Math.exp((p.tumble > 0 ? -12 : -20) * dt);
        p.ang += wrap(th - p.ang) * blend;
    }

    private void stepLine(float dt) {
        Entity f = p.line;
        double s = p.speed;
        s += (330 - 3.3e-4 * s * s) * dt;
        s = Math.max(Math.max(780, minSpeed()), Math.min(s, maxSpeed()));
        p.speed = s;
        double nx = p.x + s * dt * 0.95;
        if (nx >= f.x2 || f.dead) {
            p.vx = s;
            p.vy = -330;
            leaveGround();
            return;
        }
        double slope = (f.lineY(nx + 4) - f.lineY(nx - 4)) / 8;
        p.ang += wrap(Math.atan(slope) - p.ang) * (1 - Math.exp(-20 * dt));
        p.x = nx;
        p.y = f.lineY(nx);
        p.vx = s;
        p.vy = s * slope;
        grindTime += dt;
        trickScore += (int) (grindTime * 20) - (int) ((grindTime - dt) * 20);
        charge(0.09f * dt);
        if (rng.chance(dt * 40)) {
            fx.add(Fx.SPARK, p.x - 10, p.y, rng.range(80, 420), -rng.range(20, 260), rng.range(0.2f, 0.45f), 3,
                    rng.chance(0.5f) ? 0xFFFFE27A : 0xFF8FE3FF);
        }
    }

    private void stepKite(float dt) {
        p.airTime += dt;
        double target = holding ? -470 : 250;
        p.vy += (target - p.vy) * (1 - Math.exp(-(holding ? 6 : 3.4) * dt));
        p.vx += ((boost > 0 ? 1400 : 900) - p.vx) * (1 - Math.exp(-2 * dt));
        p.speed = p.vx;
        p.x += p.vx * dt;
        p.y += p.vy * dt;
        double g = ter.y(p.x);
        if (ter.gap(p.x)) g = Math.min(g, p.y + 200);
        if (p.y > g - 24) {
            p.y = g - 24;
            p.vy = Math.min(p.vy, ter.slope(p.x) * p.vx);
        }
        if (p.y < g - 520) {
            p.y = g - 520;
            p.vy = Math.max(p.vy, 0);
        }
        p.ang += wrap(Math.atan2(p.vy, p.vx) * 0.7 - p.ang) * (1 - Math.exp(-8 * dt));
    }

    private void stepAir(float dt) {
        double px = p.x, py = p.y;
        p.airTime += dt;
        p.sinceGround += dt;
        double apex = p.stomping ? 1 : apexScale(p.vy);
        p.vy += G * gravityScale() * apex * dt;
        if (p.stomping) p.vy += 4200 * dt;
        p.vy = Math.min(p.vy, 2100);
        if (p.slowT > 0) p.vx += (p.slowTo - p.vx) * (1 - Math.exp(-11 * dt));
        else if (boost > 0) p.vx = approach(p.vx, 1400, 1100 * dt);
        else if (p.vx < 420 && p.tumble <= 0) p.vx = approach(p.vx, 420, 400 * dt);
        p.x += p.vx * dt;
        p.y += p.vy * dt;
        p.speed = p.vx;

        boolean canAct = p.tumble <= 0 && holding && holdT > 0.09f;
        if (p.mount == Player.YAK && canAct && holdT > 0.17f && !p.stomping && p.airTime > 0.14) {
            p.stomping = true;
            p.vy = Math.max(p.vy, 420);
        }
        if (p.mount == Player.WOK) {
            double m = p.wokSpin % TAU;
            if (canAct) p.wokSpin += 12.5 * dt;
            else if (m > 0.05) p.wokSpin += Math.min(12.5 * dt, TAU - m);
        }
        // 翻跟头
        if (p.tumble > 0) {
            p.ang = turnToward(p.ang, ter.angle(p.x + p.vx * 0.2), 9 * dt);
        } else {
            boolean flipping = canAct && (p.mount == Player.NONE || p.mount == Player.HARE);
            if (flipping) p.angVel = approach(p.angVel, -FLIP_SPEED, FLIP_ACC * dt);
            else p.angVel = approach(p.angVel, 0, FLIP_STOP * dt);
            p.ang += p.angVel * dt;
            p.spun += p.angVel * dt;
            if (!flipping) {
                // 松手后轻轻帮忙摆正
                double aim = ter.angle(p.x + p.vx * 0.2);
                double diff = wrap(aim - p.ang);
                if (Math.abs(diff) < 1.25 || p.mount == Player.YAK || p.mount == Player.WOK || p.softLanding) {
                    double r = p.mount == Player.YAK || p.mount == Player.WOK || p.softLanding ? 7 : 2.6;
                    p.ang = turnToward(p.ang, aim, r * dt);
                }
            }
        }

        // 落在彩旗索上
        for (int i = 0, n = ents.size(); i < n; i++) {
            Entity f = ents.get(i);
            if (f.type != Entity.FLAGS || f.dead || p.x < f.x || p.x > f.x2 - 40) continue;
            double ly = f.lineY(p.x);
            if (py <= f.lineY(px) + 6 && p.y >= ly && p.vy > -40 && p.tumble <= 0) {
                p.y = ly;
                if (!settle(Math.atan((f.y2 - f.y) / (f.x2 - f.x)))) return;
                p.line = f;
                p.speed = Math.max(780, p.vx);
                p.airTime = 0;
                emit(E_GRIND, 0);
                return;
            }
        }
        // 落在屋顶上
        for (int i = 0, n = ents.size(); i < n; i++) {
            Entity c = ents.get(i);
            if (c.type != Entity.CABIN || c.dead || p.x < c.x || p.x > c.x2) continue;
            double ry = ter.y(p.x) - c.roofHeight(p.x);
            double prevRy = ter.y(px) - c.roofHeight(px);
            if (py <= prevRy + 16 && p.y >= ry && px >= c.x - 30) {
                p.roof = c;
                p.y = ry;
                if (p.stomping) {
                    smash(c, 0);
                    p.roof = null;
                    p.y = py;
                    return;
                }
                land(Math.atan(surfaceSlope(p.x)));
                if (p.grounded && !c.passed) {
                    c.passed = true;
                    roofs++;
                    trickScore += 30;
                }
                return;
            }
        }
        boolean gapHere = ter.gap(p.x);
        if (gapHere) {
            overGap = true;
            if (p.y > ter.y(p.x) + 150) fall();
            return;
        }
        double ty = ter.y(p.x);
        if (p.y >= ty) {
            if (ter.gap(px) && p.y - ty > 55) { // 撞上对岸冰壁
                p.x = px;
                fall();
                return;
            }
            p.y = ty;
            land(Math.atan(ter.slope(p.x)));
            if (p.grounded && overGap) {
                overGap = false;
                crevasses++;
                trickScore += 80;
                charge(0.09f);
                fx.label("飞越冰裂缝！", 0xFF9BE8FF, 32);
            }
        }
    }

    private void fall() {
        overGap = false;
        if (p.mount != Player.NONE || shield || boost > 0) {
            if (p.mount != Player.NONE) {
                loseMount();
                fx.label("顺风车把你弹了上来！", 0xFFFFE27A, 30);
            } else if (boost <= 0) {
                shield = false;
                fx.label("护身铃救了你！", 0xFF9BE8FF, 30);
                emit(E_SHIELD, 0);
            }
            p.y = Math.min(p.y, ter.y(p.x) + 100);
            p.vy = -1050;
            p.vx = Math.max(p.vx, 820);
            p.softLanding = true;
            p.stomping = false;
            return;
        }
        fellInCrevasse = true;
        p.vx *= 0.45;
        gameOver();
    }

    /** 检查落地姿态并结算空中动作。返回 false 表示摔了 */
    private boolean settle(double surface) {
        double diff = wrap(p.ang - surface);
        int turns = (int) Math.floor((Math.abs(p.spun) + 1.15) / TAU);
        boolean forgiving = p.mount == Player.WOK || p.mount == Player.YAK || p.softLanding || boost > 0
                || p.invuln > 0;
        boolean wasSoft = p.softLanding;
        p.softLanding = false;
        if (p.mount == Player.WOK) {
            int spins = (int) Math.floor((p.wokSpin + 0.6) / TAU);
            if (spins > 0) {
                trickScore += 60 * spins * spins;
                charge(0.12f * spins);
                fx.label(spins > 1 ? "锅旋 ×" + spins : "锅旋！", 0xFFFFC266, 30);
                emit(E_FLIP, spins);
            }
            p.wokSpin = 0;
        }
        if (!forgiving && Math.abs(diff) > 1.08) {
            crash();
            return false;
        }
        if (turns > 0) {
            flips += turns;
            trickScore += 100 * turns * turns;
            charge(0.19f * turns + (turns > 1 ? 0.08f : 0));
            p.vx += 190 * Math.min(3, turns);
            fx.label(turns > 1 ? "后空翻 ×" + turns : "后空翻！", 0xFFFFE27A, 30 + 4 * Math.min(turns, 4));
            emit(E_FLIP, turns);
            report(Missions.CHAIN, turns, false);
        }
        if (!wasSoft && Math.abs(diff) < 0.24 && p.airTime > 0.45 && p.mount != Player.YAK) {
            perfects++;
            trickScore += 40;
            charge(0.04f);
            p.vx += 90;
            if (turns == 0) fx.label("完美落地", 0xFFBDF5C8, 28);
            emit(E_PERFECT, 0);
        }
        p.spun = 0;
        p.angVel = 0;
        return true;
    }

    private void land(double surface) {
        double hit = p.vy - p.vx * Math.tan(surface);
        boolean stomp = p.stomping;
        p.stomping = false;
        double along = p.vx * Math.cos(surface) + p.vy * Math.sin(surface) * 0.6;
        boolean ok = settle(surface);
        p.grounded = true;
        p.airJumps = p.mount == Player.HARE ? 2 : 0;
        if (ok) {
            p.speed = Math.max(minSpeed() * 0.85, Math.min(maxSpeed(), along));
            if (p.airTime > 0.12) {
                p.squash = (float) Math.min(1, hit / 900);
                int n = 4 + (int) Math.min(14, Math.max(0, hit) / 80);
                fx.burst(Fx.SNOW, p.x, p.y, n, 230, 150, 0.5f, 4.5f, 0xFFFFFFFF, (float) p.speed * 0.45f);
                emit(E_LAND, (int) Math.max(0, hit));
            }
        } else {
            p.speed = Math.max(330, Math.min(maxSpeed(), along));
            p.slowTo = Math.max(330, along * 0.45);
        }
        p.airTime = 0;
        p.sinceGround = 0;
        if (stomp) shockwave();
        if (ok && buffer > 0 && p.tumble <= 0) jump();
    }

    private void shockwave() {
        stomps++;
        shake = 1;
        ax -= 420;
        fx.add(Fx.RING, p.x, p.y, 0, 0, 0.45f, 30, 0xFFFFFFFF);
        fx.burst(Fx.PUFF, p.x, p.y, 16, 420, 120, 0.7f, 14, 0xFFFFFFFF, (float) p.speed * 0.4f);
        for (int i = 0; i < ents.size(); i++) {
            Entity e = ents.get(i);
            if (e.dead || e.x < p.x - 140 || e.x > p.x + 620) continue;
            if (e.type == Entity.ROCK || e.type == Entity.STUMP || e.type == Entity.SNOWMAN
                    || e.type == Entity.CABIN) smash(e, 0);
        }
        emit(E_STOMP, 0);
    }

    private void crash() {
        if (p.mount != Player.NONE) {
            loseMount();
            shake = Math.max(shake, 0.6f);
            return;
        }
        if (shield) {
            shield = false;
            p.invuln = 1.5f;
            fx.burst(Fx.STAR, p.x, p.y - 35, 16, 300, 0, 0.6f, 6, 0xFF9BE8FF, (float) p.vx);
            fx.label("护身铃挡下了！", 0xFF9BE8FF, 30);
            emit(E_SHIELD, 0);
            return;
        }
        p.tumble = Rig.CRASH_TIME - 0.05f;
        p.invuln = 2.2f;
        p.slowT = 0.3f;
        p.slowTo = Math.max(330, p.speed * 0.45);
        meter *= 0.35f;
        bellChain = 0;
        p.stomping = false;
        shake = 1;
        fx.burst(Fx.PUFF, p.x, p.y - 10, 7, 260, 80, 0.55f, 8, 0xFFFFFFFF, (float) p.vx * 0.4f);
        fx.burst(Fx.STAR, p.x, p.y - 70, 3, 180, 100, 0.8f, 5, 0xFFFFD34D, (float) p.vx);
        emit(E_CRASH, 0);
    }

    private void loseMount() {
        if (p.mount == Player.NONE) return;
        departKind = p.mount;
        departX = p.x;
        departY = p.y;
        departT = 0;
        if (p.mount == Player.KITE) p.softLanding = true;
        p.mount = Player.NONE;
        p.mountT = 0;
        p.airJumps = 0;
        p.wokSpin = 0;
        p.stomping = false;
        p.invuln = Math.max(p.invuln, 1.3f);
        p.vy = -430;
        p.vx = Math.max(p.speed, 620);
        p.y -= 6;
        leaveGround();
        p.sinceGround = 10;
        p.softLanding = true;
        fx.burst(Fx.PUFF, departX, departY - 20, 10, 160, 40, 0.5f, 10, 0xFFFFFFFF, (float) p.vx * 0.4f);
        emit(E_DISMOUNT, departKind);
    }

    private void mount(Entity e) {
        e.dead = true;
        p.mount = e.kind;
        p.mountT = Player.MOUNT_TIME[e.kind];
        p.airJumps = e.kind == Player.HARE ? 2 : 0;
        p.spun = 0;
        p.angVel = 0;
        p.wokSpin = 0;
        p.softLanding = true;
        kindsMask |= 1 << e.kind;
        charge(0.05f);
        if (p.grounded) p.ang = Math.atan(surfaceSlope(p.x));
        else p.ang = 0;
        if (e.kind == Player.KITE) {
            p.vx = Math.max(p.speed, 800);
            p.vy = -520;
            leaveGround();
            // 在前方天上撒一路铃铛
            for (int i = 0; i < 46; i++) {
                double bx = p.x + 520 + i * 130;
                level.ensure(bx + 200);
                Entity b = new Entity(Entity.BELL, bx, ter.y(bx) - 260 - 150 * Math.sin(i * 0.42));
                b.r = 14;
                b.seed = i * 0.4f;
                ents.add(b);
            }
        }
        fx.burst(Fx.STAR, p.x, p.y - 40, 14, 260, 60, 0.6f, 6, 0xFFFFE27A, (float) p.speed);
        fx.label("搭上 " + Player.MOUNT_NAMES[e.kind] + "！", 0xFFFFFFFF, 34);
        emit(E_MOUNT, e.kind);
    }

    /** 给顺风槽充能：冲刺中不充，冲得越多下一次越难 */
    private void charge(float amount) {
        if (boost > 0) return;
        meter = Math.min(1, meter + amount / (1 + 0.12f * Math.min(8, boosts)));
    }

    private void startBoost() {
        boost = 5;
        meter = 0;
        boosts++;
        p.tumble = 0;
        p.slowT = 0;
        shake = 0.5f;
        fx.add(Fx.RING, p.x, p.y - 35, (float) p.speed, 0, 0.4f, 20, 0xFFFFE27A);
        fx.label("顺风冲刺！", 0xFFFFD257, 42);
        emit(E_BOOST, 0);
    }

    private boolean smasher() {
        return boost > 0 || p.mount == Player.YAK || p.mount == Player.WOK || p.stomping;
    }

    private void smash(Entity e, int bonus) {
        if (e.dead) return;
        e.dead = true;
        double cx = e.type == Entity.CABIN ? Math.max(e.x, Math.min(p.x + 60, e.x2)) : e.x;
        double cy = ter.y(cx) - 30;
        int col = e.type == Entity.SNOWMAN ? 0xFFFFFFFF : e.type == Entity.ROCK ? 0xFF8892A6 : 0xFF9A6A45;
        float push = (float) p.speed * 0.6f;
        fx.burst(Fx.DEBRIS, cx, cy, e.type == Entity.CABIN ? 40 : 14, e.type == Entity.CABIN ? 520 : 340, 420,
                0.9f, e.type == Entity.CABIN ? 9 : 6, col, push);
        fx.burst(Fx.PUFF, cx, cy, 6, 180, 60, 0.5f, 10, 0xFFFFFFFF, push * 0.6f);
        if (e.type == Entity.SNOWMAN) {
            snowmen++;
            fx.add(Fx.DEBRIS, cx, cy - 30, push, -520, 1.1f, 7, 0xFFFF8A3D); // 胡萝卜鼻子飞走
        } else {
            smashed++;
        }
        trickScore += 30 + bonus;
        charge(0.022f);
        shake = Math.max(shake, e.type == Entity.CABIN ? 0.9f : 0.35f);
        emit(E_SMASH, e.type);
    }

    private void interact(float dt) {
        double cx = p.x, cy = p.y - (p.mount == Player.KITE ? 10 : CENTER);
        double half = p.mount == Player.YAK ? 46 : p.mount == Player.WOK ? 40 : p.mount == Player.HARE ? 34 : 16;
        double prevX = p.x - p.vx * dt;
        for (int i = 0; i < ents.size(); i++) {
            Entity e = ents.get(i);
            if (e.dead) continue;
            double dx = e.x - cx;
            if (e.type == Entity.CABIN) {
                // 迎面撞墙
                double front = p.x + half;
                double prevFront = prevX + half;
                if (!e.passed && p.roof != e && p.mount != Player.KITE && prevFront <= e.x && front > e.x
                        && p.y > ter.y(e.x) - Entity.CABIN_EAVE + 18) {
                    if (smasher()) {
                        smash(e, 60);
                    } else if (p.invuln <= 0) {
                        e.passed = true;
                        crash();
                    } else {
                        e.passed = true;
                    }
                }
                continue;
            }
            if (e.type == Entity.FLAGS) continue;
            if (dx > 420 || dx < -200) continue;
            switch (e.type) {
                case Entity.BELL: {
                    double dy = e.y - cy;
                    boolean pull = magnet > 0 || boost > 0;
                    if (pull && dx * dx + dy * dy < 330 * 330) {
                        double d = Math.sqrt(dx * dx + dy * dy) + 1;
                        double step = (900 + p.speed) * dt;
                        e.x -= dx / d * step;
                        e.y -= dy / d * step;
                    }
                    double reach = 46 + half * 0.6;
                    if (dx * dx + dy * dy * 0.7 < reach * reach) {
                        e.dead = true;
                        bells++;
                        report(Missions.TOTAL_BELLS, 1, true);
                        bellChain++;
                        bellChainT = 0.7f;
                        charge(0.0022f);
                        trickScore += 2;
                        fx.burst(Fx.STAR, e.x, e.y, 3, 110, 0, 0.35f, 4, 0xFFFFE27A, (float) p.speed * 0.5f);
                        emit(E_BELL, bellChain);
                    }
                    break;
                }
                case Entity.ROCK:
                case Entity.STUMP: {
                    double top = e.y - e.r * (e.type == Entity.ROCK ? 1.05 : 0.95);
                    if (p.mount != Player.KITE && Math.abs(dx) < e.r * 0.8 + half * 0.7 && p.y > top + 4) {
                        if (smasher()) smash(e, 0);
                        else if (p.invuln <= 0 && !e.passed) {
                            e.passed = true;
                            crash();
                        }
                    } else if (!e.passed && dx < -e.r) {
                        e.passed = true;
                        if (!p.grounded && p.mount == Player.NONE && top - p.y < 34 && top - p.y >= -4) {
                            charge(0.07f);
                            trickScore += 25;
                            fx.label("惊险！", 0xFFFFB08A, 26);
                        }
                    }
                    break;
                }
                case Entity.SNOWMAN:
                    if (p.mount != Player.KITE && Math.abs(dx) < 22 + half && p.y > e.y - 72) {
                        smash(e, 20);
                        if (boost <= 0 && p.mount == Player.NONE) p.speed *= 0.95;
                    }
                    break;
                case Entity.MOUNT:
                    e.x += 70 * dt;
                    e.y = ter.y(e.x);
                    if (p.mount == Player.NONE && p.tumble <= 0 && Math.abs(e.x - cx) < 52 && p.y > e.y - 110
                            && p.y < e.y + 40) mount(e);
                    break;
                case Entity.POWER: {
                    double dy = e.y - cy;
                    if (dx * dx + dy * dy < 70 * 70) {
                        e.dead = true;
                        if (e.kind == Entity.MAGNET) {
                            magnet = 10;
                            fx.label("吸铃磁石", 0xFFFF8E8E, 30);
                        } else if (e.kind == Entity.SHIELD) {
                            shield = true;
                            fx.label("护身铃", 0xFF9BE8FF, 30);
                        } else {
                            meter = 1;
                            fx.label("热姜汤！", 0xFFFFB347, 30);
                        }
                        fx.burst(Fx.STAR, e.x, e.y, 12, 240, 0, 0.6f, 6, 0xFFFFFFFF, (float) p.speed * 0.8f);
                        emit(E_POWER, e.kind);
                    }
                    break;
                }
                default:
                    break;
            }
        }
    }

    private void stepAvalanche(float dt) {
        double m = (p.x - startX) / UPM;
        double target = 620 + 400 * Math.min(1, m / 2500) + Math.min(330, Math.max(0, m - 2500) / 9);
        double gap = p.x - ax;
        double v = target;
        if (gap > 1000) v += (gap - 1000) * 1.1;
        else if (gap < 330) v *= 0.9;
        double wake = Math.min(1, time / 5.0);
        av = v * wake * wake;
        if (boost > 0) av = Math.min(av, p.speed * 0.72);
        ax += av * dt;
        if (gap < 62) {
            if (p.mount != Player.NONE) {
                loseMount();
                ax = p.x - 640;
                p.vx = 1300;
                p.speed = 1300;
                fx.label("顺风车替你挡了一下！", 0xFFFFE27A, 30);
            } else if (shield) {
                shield = false;
                ax = p.x - 620;
                p.speed = Math.max(p.speed, 1200);
                p.vx = Math.max(p.vx, 1200);
                p.invuln = 1.5f;
                fx.label("护身铃震退了雪崩！", 0xFF9BE8FF, 30);
                emit(E_SHIELD, 0);
            } else {
                gameOver();
            }
        }
    }

    private void gameOver() {
        if (over) return;
        over = true;
        overT = 0;
        shake = 1.2f;
        holding = false;
        boost = 0;
        av = Math.max(av, 700);
        emit(E_OVER, 0);
    }

    private void prune() {
        if (ents.isEmpty()) return;
        double limit = Math.min(ax, p.x - 1400) - 300;
        for (int i = ents.size() - 1; i >= 0; i--) {
            Entity e = ents.get(i);
            if (e.right() < limit || (e.dead && e.x < p.x - 700 && e.type != Entity.CABIN)) ents.remove(i);
            else if (e.type == Entity.MOUNT && !e.dead && e.x < ax) ents.remove(i);
        }
    }

    private void report(int type, int value, boolean add) {
        int slot = missions.report(type, value, add);
        if (slot >= 0) {
            fx.label("任务完成！", 0xFF9DFFB0, 32);
            emit(E_MISSION, slot);
        }
    }

    private void reportMissions() {
        report(Missions.DIST, meters(), false);
        report(Missions.BELLS, bells, false);
        report(Missions.FLIPS, flips, false);
        report(Missions.PERFECT, perfects, false);
        report(Missions.SNOWMEN, snowmen, false);
        report(Missions.SMASH, smashed, false);
        report(Missions.GRIND, (int) grindTime, false);
        report(Missions.BOOSTS, boosts, false);
        report(Missions.RIDE_YAK, (int) (rideDist[Player.YAK] / UPM), false);
        report(Missions.RIDE_HARE, (int) (rideDist[Player.HARE] / UPM), false);
        report(Missions.RIDE_WOK, (int) (rideDist[Player.WOK] / UPM), false);
        report(Missions.RIDE_KITE, (int) (rideDist[Player.KITE] / UPM), false);
        report(Missions.KINDS, Integer.bitCount(kindsMask), false);
        report(Missions.CREVASSE, crevasses, false);
        report(Missions.ROOF, roofs, false);
        report(Missions.STOMP, stomps, false);
    }

    // ---------------------------------------------------------------- 小工具

    static double wrap(double a) {
        a %= TAU;
        if (a > Math.PI) a -= TAU;
        if (a < -Math.PI) a += TAU;
        return a;
    }

    private static double approach(double v, double target, double step) {
        if (v < target) return Math.min(target, v + step);
        return Math.max(target, v - step);
    }

    private static double turnToward(double a, double target, double step) {
        double d = wrap(target - a);
        if (Math.abs(d) <= step) return a + d;
        return a + Math.signum(d) * step;
    }
}
