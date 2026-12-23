package io.github.capsopasme.snowyhitch.game;

import java.util.ArrayList;

/** 一局游戏的全部状态与规则：自动向前跑，跳、滑铲、斩击。不依赖任何安卓类，可以直接在电脑上跑。 */
public final class World {
    public static final double G = 2050;
    public static final double UPM = Level.UNITS_PER_M;

    public static final int E_JUMP = 0, E_LAND = 1, E_AIRJUMP = 2, E_SLIDE = 3, E_SWING = 4, E_KILL = 5, E_CLANG = 6,
            E_STOMP = 7, E_HURT = 8, E_FALL = 9, E_REFLECT = 10, E_MOUNT = 11, E_DISMOUNT = 12, E_BOOST = 13,
            E_QUAKE = 14, E_OVER = 15, E_SHIELD = 16, E_POWER = 17, E_MISSION = 18, E_GRIND = 19, E_SMASH = 20,
            E_DODGE = 21, E_WARN = 22, E_DIVE = 23, EVENTS = 24;

    public interface Listener {
        void event(int e, int arg);
    }

    public static final float SLIDE_TIME = 0.62f, SWING_TIME = HeroRig.SWING, BOOST_TIME = 5;
    private static final double JUMP = 770, AIR_JUMP = 720;

    public final Terrain ter = new Terrain();
    public final ArrayList<Entity> ents = new ArrayList<>();
    private final ArrayList<Entity> born = new ArrayList<>(); // 本步新生成的（雪球），步末再并入
    public final Player p = new Player();
    public final Fx fx = new Fx();
    private final Rng rng = new Rng(1);
    private final Level level;
    public final Missions missions;
    private final Listener listener;

    public boolean running, over, fell;
    public double time, startX;
    public int kills, slides, stomps, reflects, gaps, roofs, boosts, kindsMask, bestCombo, tricks;
    private double grindTime;
    private final double[] rideDist = new double[5];
    public int combo;
    public float comboT;
    public float meter, boost;
    public boolean shield;
    public float shake;
    public float overT;
    private boolean overGap;
    private float sprayAcc, runAcc;

    // 最近一次击杀 / 受伤的位置，画面特效用
    public double hitX, hitY;

    // 刚离开的坐骑（画它跑走）
    public int departKind;
    public double departX, departY;
    public float departT = 9;

    private float jumpBuf, swingBuf, slideBuf;

    public World(Store store, Listener l) {
        missions = new Missions(store);
        listener = l;
        level = new Level(ter, ents, rng);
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
        born.clear();
        running = over = fell = false;
        time = 0;
        startX = p.x;
        kills = slides = stomps = reflects = gaps = roofs = boosts = kindsMask = bestCombo = tricks = 0;
        grindTime = 0;
        java.util.Arrays.fill(rideDist, 0);
        combo = 0;
        comboT = 0;
        meter = boost = 0;
        shield = false;
        shake = overT = 0;
        departT = 9;
        departKind = 0;
        jumpBuf = swingBuf = slideBuf = 0;
        overGap = false;
    }

    public void start() {
        running = true;
        p.speed = 320;
        missions.startRun();
    }

    public int meters() {
        return (int) ((p.x - startX) / UPM);
    }

    public int score() {
        return (meters() + tricks) * missions.multiplier();
    }

    private void emit(int e, int arg) {
        if (listener != null) listener.event(e, arg);
    }

    // ---------------------------------------------------------------- 输入（手势）

    /** 上滑 */
    public void jump() {
        jumpBuf = 0.13f;
        if (running && !over) tryJump();
    }

    /** 下滑：地上滑铲，空中下劈 */
    public void down() {
        slideBuf = 0.16f;
        if (running && !over) tryDown();
    }

    /** 点按 */
    public void attack() {
        swingBuf = 0.16f;
        if (running && !over) trySwing();
    }

    /** 骑风筝时手指上下拖动（正 = 往下） */
    public void steer(double dy) {
        p.aim = Math.max(70, Math.min(430, p.aim - dy));
    }

    private boolean tryJump() {
        if (p.mount == Player.KITE) {
            p.aim = Math.min(430, p.aim + 110);
            jumpBuf = 0;
            return true;
        }
        if (p.grounded || p.line != null || p.sinceGround < 0.09) {
            leap();
        } else if (p.airJumps > 0 && !p.diving) {
            p.airJumps--;
            p.vy = -(p.mount == Player.HARE ? 760 : p.mount == Player.YAK ? 600 : AIR_JUMP);
            p.flipT = 0;
            fx.burst(Fx.PUFF, p.x - 6, p.y, 6, 110, 0, 0.38f, 7, 0xFFFFFFFF, (float) p.vx * 0.5f);
            emit(E_AIRJUMP, p.airJumps);
        } else {
            return false;
        }
        jumpBuf = 0;
        return true;
    }

    private boolean tryDown() {
        if (p.mount == Player.KITE) {
            p.aim = Math.max(70, p.aim - 110);
            slideBuf = 0;
            return true;
        }
        if (p.line != null) { // 从绳子上翻下去
            leave();
            p.sinceGround = 10;
            p.vy = 260;
        }
        if (p.grounded) {
            if (p.mount == Player.YAK) {
                if (p.quakeT > 0) return false;
                quake();
            } else if (p.mount != Player.WOK) {
                p.slideT = SLIDE_TIME;
                emit(E_SLIDE, 0);
            }
        } else if (!p.diving) {
            p.diving = true;
            p.flipT = 9;
            p.vy = Math.max(p.vy, 1150);
            emit(E_DIVE, 0);
        }
        slideBuf = 0;
        return true;
    }

    private boolean trySwing() {
        if (p.swing >= 0 && p.swingT < SWING_TIME * 0.62f || p.hurtT < 0.22f) return false;
        p.swing = p.swingT < SWING_TIME + 0.42f && p.swing >= 0 ? (p.swing + 1) % 3 : 0;
        p.swingT = 0;
        p.swings++;
        if (p.slideT > 0 && !ceiling()) p.slideT = 0;
        if (!p.grounded && p.line == null && p.mount != Player.KITE && !p.diving) p.vy = Math.min(p.vy, 90);
        swingBuf = 0;
        emit(E_SWING, p.swing);
        return true;
    }

    private void leap() {
        double j = p.mount == Player.YAK ? 690 : p.mount == Player.HARE ? 840 : JUMP;
        if (p.grounded) {
            double th = Math.atan(surfaceSlope(p.x));
            p.vx = p.speed * Math.cos(th);
            p.vy = Math.min(p.speed * Math.sin(th), 80) * 0.5 - j;
        } else {
            p.vy = -j * 0.96;
        }
        leave();
        p.sinceGround = 10;
        fx.burst(Fx.SNOW, p.x, p.y, 8, 170, 110, 0.4f, 4.5f, 0xFFFFFFFF, (float) p.vx * 0.35f);
        emit(E_JUMP, p.mount);
    }

    private void leave() {
        p.grounded = false;
        p.roof = null;
        p.line = null;
        p.slideT = 0;
        p.airTime = 0;
        p.airJumps = p.mount == Player.HARE ? 2 : 1;
    }

    // ---------------------------------------------------------------- 主步进

    public void step(float dt) {
        time += dt;
        fx.update(dt);
        shake = Math.max(0, shake - dt * 2.6f);
        departT += dt;
        p.stride += dt * (float) (4 + p.speed / 90);
        p.hurtT += dt;
        p.flipT += dt;
        if (!running) return;
        if (over) {
            overT += dt;
            if (fell && overT < 1.2f) {
                p.vy += G * dt;
                p.y += p.vy * dt;
                p.x += p.vx * dt;
                p.vx *= Math.exp(-5 * dt);
            }
            return;
        }
        p.swingT += dt;
        if (jumpBuf > 0 && (jumpBuf -= dt) > 0) tryJump();
        if (slideBuf > 0 && (slideBuf -= dt) > 0) tryDown();
        if (swingBuf > 0 && (swingBuf -= dt) > 0) trySwing();
        if (p.invuln > 0) p.invuln -= dt;
        if (p.quakeT > 0) p.quakeT -= dt;
        if (p.slideT > 0) {
            p.slideT -= dt;
            if (p.slideT <= 0 && ceiling()) p.slideT = 0.05f; // 头顶还压着东西就继续贴地
        }
        if (comboT > 0 && (comboT -= dt) <= 0) combo = 0;
        if (boost > 0 && (boost -= dt) <= 0) {
            boost = 0;
            p.invuln = Math.max(p.invuln, 1.2f);
        }
        if (p.mount == Player.WOK) p.wokSpin += dt * (p.swing >= 0 && p.swingT < SWING_TIME ? 26 : 5);

        double before = p.x;
        if (p.mount == Player.KITE) stepKite(dt);
        else if (p.line != null) stepLine(dt);
        else if (p.grounded) stepGround(dt);
        else stepAir(dt);
        if (over) return;

        if (p.mount != Player.NONE) {
            rideDist[p.mount] += p.x - before;
            p.mountT -= dt;
            if (p.mountT <= 0) loseMount();
        }
        level.ensure(p.x + 6000);
        interact(dt);
        if (!born.isEmpty()) {
            ents.addAll(born);
            born.clear();
        }
        prune();
        reportMissions();
        if (meter >= 1 && boost <= 0) startBoost();
        trail(dt);
    }

    private void trail(float dt) {
        if (p.grounded && p.mount != Player.KITE && p.speed > 200) {
            // 滑铲犁出一道雪浪，跑步只在脚下溅一点
            boolean plough = p.slideT > 0 || p.mount == Player.WOK;
            sprayAcc += dt * (float) (plough ? 40 + p.speed / 9 : 9 + p.speed / 60);
            while (sprayAcc >= 1) {
                sprayAcc -= 1;
                if (p.mount == Player.WOK) {
                    fx.add(Fx.SPARK, p.x - 34, p.y - 4, (float) p.speed * rng.range(0.3f, 0.7f), -rng.range(40, 330),
                            rng.range(0.15f, 0.4f), rng.range(2, 4), rng.chance(0.5f) ? 0xFFFFD36B : 0xFFFF9140);
                } else if (plough) {
                    fx.add(Fx.SNOW, p.x + rng.range(-20, 34), p.y - rng.range(0, 5), (float) p.speed * rng.range(0.35f, 0.8f),
                            -rng.range(40, 260), rng.range(0.22f, 0.5f), rng.range(2.5f, 6f), 0xFFFFFFFF);
                } else {
                    fx.add(Fx.SNOW, p.x - rng.range(4, 22), p.y - rng.range(0, 3), (float) p.speed * rng.range(0.15f, 0.4f),
                            -rng.range(20, 120), rng.range(0.18f, 0.34f), rng.range(1.8f, 3.8f), 0xFFFFFFFF);
                }
            }
        }
    }

    // ---------------------------------------------------------------- 移动

    /** 当前里程下的奔跑速度：越跑越快，慢慢封顶 */
    static double pace(double m) {
        return 540 + 330 * (1 - Math.exp(-m / 1700)) + Math.min(150, Math.max(0, m - 3000) / 28);
    }

    private double cruise() {
        double v = pace(meters());
        if (boost > 0) return 1380;
        switch (p.mount) {
            case Player.YAK:
                return v * 1.08;
            case Player.HARE:
                return v * 1.12;
            case Player.WOK:
                return v * 1.34;
            case Player.KITE:
                return v * 1.22;
            default:
                return v;
        }
    }

    private double top(Entity c, double x) {
        return c.type == Entity.PLAT ? c.y : ter.y(x) - c.roofHeight(x);
    }

    private double surfaceY(double x) {
        Entity c = p.roof;
        return c != null ? top(c, x) : ter.y(x);
    }

    private double surfaceSlope(double x) {
        Entity c = p.roof;
        if (c == null) return ter.slope(x);
        if (c.type == Entity.PLAT) return 0;
        double k = (c.r - Entity.CABIN_EAVE) / ((c.x2 - c.x) * 0.5);
        return ter.slope(x) + (x < (c.x + c.x2) * 0.5 ? -k : k);
    }

    private void stepGround(float dt) {
        if (p.roof != null && (p.roof.dead || p.x > p.roof.x2 || p.x < p.roof.x)) p.roof = null;
        double th = Math.atan(surfaceSlope(p.x));
        double want = cruise() * (1 + 0.32 * Math.sin(th)) * (p.slideT > 0 ? 1.12 : 1);
        if (p.hurtT < 0.55f) want *= 0.62;
        if (p.swing >= 0 && p.swingT < 0.16f) want += 170; // 挥爪带一小步突进
        double s = p.speed;
        s += (want - s) * (1 - Math.exp(-(s < want ? 4.2 : 5.5) * dt));
        p.speed = s;
        double nx = p.x + s * Math.cos(th) * dt;
        double vy = s * Math.sin(th);
        double predicted = p.y + vy * dt + 0.5 * G * dt * dt;
        boolean onRoof = p.roof != null && nx <= p.roof.x2;
        if (p.roof != null && !onRoof) p.roof = null;
        double ground = surfaceY(nx);
        boolean open = ter.gap(nx) && p.roof == null;
        // 小坡小坎贴着跑，断崖和缺口才真的离地
        double stick = 0.055 * s * dt * 10 + 0.4;
        if (open || ground > predicted + stick) {
            p.vx = s * Math.cos(th);
            p.vy = Math.max(0, vy) * 0.6 + G * dt;
            p.x = nx;
            p.y += vy * dt;
            leave();
            p.sinceGround = 0;
            return;
        }
        p.x = nx;
        p.y = ground;
        p.vx = s * Math.cos(th);
        p.vy = vy;
        p.sinceGround = 0;
        p.ang += wrap(th - p.ang) * (1 - Math.exp(-18 * dt));
        if (p.roof != null && p.roof.type == Entity.PLAT && p.roof.kind == Entity.CRUMBLE) p.roof.awake = true;
    }

    private void stepLine(float dt) {
        Entity f = p.line;
        double s = p.speed;
        s += (Math.max(780, cruise()) - s) * (1 - Math.exp(-5 * dt));
        p.speed = s;
        double nx = p.x + s * dt * 0.97;
        if (nx >= f.x2 || f.dead) {
            p.vx = s;
            leave();
            p.vy = -420;
            p.sinceGround = 10;
            return;
        }
        double slope = (f.lineY(nx + 4) - f.lineY(nx - 4)) / 8;
        p.ang += wrap(Math.atan(slope) - p.ang) * (1 - Math.exp(-20 * dt));
        p.x = nx;
        p.y = f.lineY(nx);
        p.vx = s;
        p.vy = s * slope;
        grindTime += dt;
        charge(0.06f * dt);
        if (rng.chance(dt * 40)) {
            fx.add(Fx.SPARK, p.x - 10, p.y, rng.range(80, 420), -rng.range(20, 260), rng.range(0.2f, 0.45f), 3,
                    rng.chance(0.5f) ? 0xFFFFC93D : 0xFF8FE3FF);
        }
    }

    private void stepKite(float dt) {
        p.airTime += dt;
        double g = floorY(p.x);
        double target = g - p.aim;
        double vy = (target - p.y) * 7;
        p.vy += (Math.max(-760, Math.min(760, vy)) - p.vy) * (1 - Math.exp(-11 * dt));
        p.vx += (cruise() - p.vx) * (1 - Math.exp(-2.4 * dt));
        p.speed = p.vx;
        p.x += p.vx * dt;
        p.y = Math.min(p.y + p.vy * dt, g - 24);
        p.ang += wrap(Math.atan2(p.vy, p.vx) * 0.6 - p.ang) * (1 - Math.exp(-8 * dt));
    }

    /** 裂缝上方按两侧连线算“地面” */
    private double floorY(double x) {
        return ter.y(x);
    }

    private void stepAir(float dt) {
        double px = p.x, py = p.y;
        p.airTime += dt;
        p.sinceGround += dt;
        double k = p.diving ? 1.5 : Math.abs(p.vy) < 170 ? 0.66 : p.vy > 0 ? 1.1 : 1;
        if (p.swing >= 0 && p.swingT < 0.17f && !p.diving) k *= 0.25; // 空中出招短暂滞空
        if (p.mount == Player.HARE) k *= 0.92;
        p.vy = Math.min(p.vy + G * k * dt, p.diving ? 2000 : 1500);
        p.vx += (Math.max(cruise(), 420) - p.vx) * (1 - Math.exp(-(boost > 0 ? 5 : 1.6) * dt));
        p.x += p.vx * dt;
        p.y += p.vy * dt;
        p.speed = p.vx;
        double aim = Math.max(-0.35, Math.min(0.5, Math.atan2(p.vy, Math.max(300, p.vx)) * 0.3));
        p.ang += wrap(aim - p.ang) * (1 - Math.exp(-7 * dt));

        for (int i = 0, n = ents.size(); i < n; i++) {
            Entity f = ents.get(i);
            if (f.dead || !f.wide() || p.x < f.x - 6 || p.x > f.x2) continue;
            if (f.type == Entity.FLAGS) {
                if (p.x > f.x2 - 40 || p.diving || p.mount == Player.YAK || p.mount == Player.WOK) continue;
                double ly = f.lineY(p.x);
                if (py <= f.lineY(px) + 6 && p.y >= ly && p.vy > -40) {
                    leave();
                    p.y = ly;
                    p.line = f;
                    p.speed = Math.max(720, p.vx);
                    emit(E_GRIND, 0);
                    return;
                }
                continue;
            }
            // 屋顶和浮板：只能从上面落上去
            double ty = top(f, p.x), was = top(f, px) + (f.type == Entity.PLAT ? 0 : 0);
            double lift = f.type == Entity.PLAT && f.kind == Entity.LIFT ? 14 : 0;
            if (py <= was + 14 + lift && p.y >= ty && p.vy > -60 && px >= f.x - 40) {
                p.roof = f;
                p.y = ty;
                land();
                if (f.type == Entity.CABIN && !f.passed) {
                    f.passed = true;
                    roofs++;
                }
                if (f.type == Entity.PLAT) f.flash = 1;
                return;
            }
        }
        double gy = ter.y(p.x);
        if (ter.gap(p.x)) {
            overGap = true;
            if (p.y > gy + 170) fall();
            return;
        }
        if (p.y >= gy) {
            if (ter.gap(px) && p.y - gy > 60) { // 撞上对岸冰壁
                p.x = px;
                fall();
                return;
            }
            p.y = gy;
            p.roof = null;
            land();
            if (overGap) {
                overGap = false;
                gaps++;
                charge(0.05f);
            }
        }
    }

    private void land() {
        double surface = Math.atan(surfaceSlope(p.x));
        double hit = p.vy - p.vx * Math.tan(surface);
        boolean dive = p.diving;
        p.diving = false;
        p.grounded = true;
        p.line = null;
        p.speed = Math.max(cruise() * 0.86, p.vx * Math.cos(surface) + p.vy * Math.sin(surface) * 0.4);
        p.airJumps = p.mount == Player.HARE ? 2 : 1;
        if (p.airTime > 0.1) {
            int n = 3 + (int) Math.min(12, Math.max(0, hit) / 90);
            fx.burst(Fx.SNOW, p.x, p.y, n, 220, 140, 0.45f, 4.5f, 0xFFFFFFFF, (float) p.speed * 0.4f);
            emit(E_LAND, (int) Math.max(0, hit));
        }
        p.airTime = 0;
        p.sinceGround = 0;
        if (dive) {
            if (p.mount == Player.YAK) quake();
            else {
                p.slideT = Math.max(p.slideT, 0.3f); // 下劈落地顺势滑出去
                fx.add(Fx.RING, p.x, p.y - 2, 0, 0, 0.3f, 16, 0xFFFFFFFF);
            }
        }
    }

    /** 牦牛震地：前方一片全碎 */
    private void quake() {
        p.quakeT = 0.9f;
        shake = 1;
        fx.add(Fx.RING, p.x, p.y, 0, 0, 0.45f, 30, 0xFFFFFFFF);
        fx.burst(Fx.PUFF, p.x, p.y, 16, 420, 120, 0.7f, 14, 0xFFFFFFFF, (float) p.speed * 0.4f);
        for (int i = 0; i < ents.size(); i++) {
            Entity e = ents.get(i);
            if (e.dead || e.x < p.x - 140 || e.x > p.x + 640 || e.type == Entity.MOUNT || e.type == Entity.POWER) continue;
            if (e.foe()) kill(e, 0);
            else if (e.type == Entity.ROCK || e.type == Entity.STUMP || e.type == Entity.SHEET) smash(e);
        }
        emit(E_QUAKE, 0);
    }

    private void fall() {
        overGap = false;
        p.diving = false;
        if (p.mount != Player.NONE || boost > 0) {
            if (p.mount != Player.NONE) loseMount();
            p.y = Math.min(p.y, ter.y(p.x) + 100);
            p.vy = -1180;
            p.vx = Math.max(p.vx, 820);
            p.airJumps = 1;
            return;
        }
        if (shield) {
            shield = false;
            emit(E_SHIELD, 0);
        } else {
            p.hp--;
            combo = 0;
            if (p.hp <= 0) {
                fell = true;
                p.vx *= 0.45;
                gameOver();
                return;
            }
        }
        // 化烟穿到对岸，重新凝出身形
        double x = p.x;
        while (ter.gap(x) || ter.gap(x + 60)) x += Terrain.DX;
        x += 70;
        hitX = p.x;
        hitY = p.y;
        p.x = x;
        p.y = ter.y(x);
        p.roof = null;
        p.grounded = true;
        p.airTime = 0;
        p.vy = 0;
        p.speed = p.vx = pace(meters()) * 0.72;
        p.ang = ter.angle(x);
        p.invuln = 1.8f;
        for (Entity e : ents) { // 落点附近不留敌人
            if (e.foe() && e.x > x - 100 && e.x < x + 420) e.dead = true;
        }
        emit(E_FALL, p.hp);
    }

    private void hurt() {
        if (p.invuln > 0 || boost > 0 || over) return;
        shake = 1;
        if (p.mount != Player.NONE) {
            loseMount();
            return;
        }
        if (shield) {
            shield = false;
            p.invuln = 1.4f;
            fx.burst(Fx.STAR, p.x, p.y - 45, 14, 300, 0, 0.6f, 6, 0xFF9BE8FF, (float) p.vx);
            emit(E_SHIELD, 0);
            return;
        }
        p.hp--;
        combo = 0;
        comboT = 0;
        meter *= 0.5f;
        p.hurtT = 0;
        p.slideT = 0;
        p.swing = -1;
        p.diving = false;
        p.invuln = 1.7f;
        if (p.hp <= 0) {
            gameOver();
            return;
        }
        if (!p.grounded && p.line == null) p.vy = Math.min(p.vy, -260);
        fx.burst(Fx.STAR, p.x + 14, p.y - 60, 5, 260, 120, 0.6f, 6, 0xFFFFD34D, (float) p.vx * 0.6f);
        emit(E_HURT, p.hp);
    }

    private void loseMount() {
        if (p.mount == Player.NONE) return;
        departKind = p.mount;
        departX = p.x;
        departY = p.y;
        departT = 0;
        p.mount = Player.NONE;
        p.mountT = 0;
        p.wokSpin = 0;
        p.diving = false;
        p.invuln = Math.max(p.invuln, 1.3f);
        p.vx = Math.max(p.speed, 560);
        p.y -= 6;
        leave();
        p.vy = -560;
        p.sinceGround = 10;
        fx.burst(Fx.PUFF, departX, departY - 20, 10, 160, 40, 0.5f, 10, 0xFFFFFFFF, (float) p.vx * 0.4f);
        emit(E_DISMOUNT, departKind);
    }

    private void mount(Entity e) {
        e.dead = true;
        p.mount = e.kind;
        p.mountT = Player.MOUNT_TIME[e.kind];
        p.airJumps = e.kind == Player.HARE ? 2 : 1;
        p.slideT = 0;
        p.diving = false;
        p.wokSpin = 0;
        kindsMask |= 1 << e.kind;
        charge(0.05f);
        if (e.kind == Player.KITE) {
            p.vx = Math.max(p.speed, 700);
            p.vy = -420;
            p.aim = 230;
            leave();
            // 天上来一队纸飞机，一路切过去
            for (int i = 0; i < 16; i++) {
                double x = p.x + 900 + i * 420;
                level.ensure(x + 200);
                Entity b = new Entity(Entity.PLANE, x, 0);
                b.home = 230 + 130 * Math.sin(i * 1.1) + (i % 3 == 2 ? 60 : 0);
                b.y = ter.y(x) - b.home;
                b.seed = rng.f();
                b.kind = 1;
                born.add(b);
            }
        }
        fx.burst(Fx.STAR, p.x, p.y - 40, 14, 260, 60, 0.6f, 6, 0xFFFFE27A, (float) p.speed);
        emit(E_MOUNT, e.kind);
    }

    /** 给无敌槽充能：冲刺中不充，冲得越多下一次越难 */
    private void charge(float amount) {
        if (boost > 0) return;
        meter = Math.min(1, meter + amount / (1 + 0.1f * Math.min(8, boosts)));
    }

    private void startBoost() {
        boost = BOOST_TIME;
        meter = 0;
        boosts++;
        shake = 0.5f;
        emit(E_BOOST, 0);
    }

    private void gameOver() {
        if (over) return;
        over = true;
        overT = 0;
        p.hp = 0;
        shake = 1.2f;
        boost = 0;
        emit(E_OVER, 0);
    }

    // ---------------------------------------------------------------- 敌人与障碍

    private boolean smasher() {
        return boost > 0 || p.mount == Player.YAK || p.mount == Player.WOK;
    }

    /** 头顶是否有挂着的画纸压着（这时不能站起来） */
    private boolean ceiling() {
        for (int i = 0; i < ents.size(); i++) {
            Entity e = ents.get(i);
            if (e.type == Entity.SHEET && !e.dead && Math.abs(e.x - p.x) < e.half() + 26) return true;
        }
        return false;
    }

    private void bump(int value) {
        combo++;
        comboT = 4.2f;
        bestCombo = Math.max(bestCombo, combo);
        tricks += value * Math.min(10, 1 + combo / 3);
    }

    private void kill(Entity e, int how) {
        if (e.dead) return;
        e.dead = true;
        kills++;
        hitX = e.x;
        hitY = e.y - (e.low() + e.high()) * 0.5;
        report(Missions.TOTAL, 1, true);
        bump(10);
        charge(e.type == Entity.CRAB ? 0.12f : 0.075f);
        Foes.shatter(fx, e, (float) p.speed, how);
        shake = Math.max(shake, 0.28f);
        emit(E_KILL, e.type);
    }

    private void smash(Entity e) {
        if (e.dead) return;
        e.dead = true;
        hitX = e.type == Entity.CABIN ? Math.max(e.x, Math.min(p.x + 60, e.x2)) : e.x;
        hitY = e.y - 30;
        if (e.type == Entity.CABIN) hitY = ter.y(hitX) - 40;
        Foes.shatter(fx, e, (float) p.speed, 1);
        tricks += 5;
        charge(0.02f);
        shake = Math.max(shake, e.type == Entity.CABIN ? 0.9f : 0.35f);
        emit(E_SMASH, e.type);
    }

    /** 斩击的有效范围（主角前方一个扇面，第三刀前后都够得着） */
    private boolean slashed(Entity e) {
        if (p.swing < 0 || p.swingT < 0.02f || p.swingT > 0.24f) return false;
        double back = p.swing == 2 || p.mount == Player.WOK ? 120 : 14, reach = p.mount == Player.NONE ? 138 : 165;
        double lift = p.mount == Player.NONE ? 0 : 40;
        double eTop = e.y - e.high(), eLow = e.y - e.low();
        return e.x + e.half() > p.x - back && e.x - e.half() < p.x + reach && eLow > p.y - 150 - lift && eTop < p.y + 34;
    }

    private void interact(float dt) {
        double left = p.x - p.half(), right = p.x + p.half(), feet = p.y - 3, head = p.y - p.tall();
        if (p.mount == Player.KITE) {
            feet = p.y + 6;
            head = p.y - 70;
        }
        for (int i = 0; i < ents.size(); i++) {
            Entity e = ents.get(i);
            if (e.flash > 0) e.flash = Math.max(0, e.flash - dt * 5);
            if (e.type == Entity.PLAT) {
                platform(e, dt);
                continue;
            }
            if (e.dead) continue;
            double dx = e.x - p.x;
            if (e.type == Entity.CABIN) {
                if (!e.passed && p.roof != e && p.mount != Player.KITE && right > e.x && right - p.vx * dt * 1.5 <= e.x
                        && p.y > top(e, e.x) + 20) {
                    e.passed = true;
                    if (smasher()) smash(e);
                    else hurt();
                }
                continue;
            }
            if (e.type == Entity.FLAGS || dx > 1700 || dx < -400) continue;
            if (e.foe()) {
                think(e, dt, dx);
                if (e.dead) continue;
            }
            boolean touch = e.x + e.half() > left && e.x - e.half() < right && e.y - e.high() < feet && e.y - e.low() > head;
            switch (e.type) {
                case Entity.MOUNT:
                    e.x += 90 * dt;
                    e.y = ter.y(e.x);
                    if (p.mount == Player.NONE && Math.abs(e.x - p.x) < 54 && p.y > e.y - 120 && p.y < e.y + 40) mount(e);
                    break;
                case Entity.POWER: {
                    double dy = e.y - (p.y - 46);
                    if (dx * dx + dy * dy < 74 * 74) pick(e);
                    break;
                }
                case Entity.ROCK:
                    if (touch && !e.passed) {
                        e.passed = true;
                        if (smasher()) smash(e);
                        else hurt();
                    }
                    if (slashed(e) && !e.awake) {
                        e.awake = true;
                        e.flash = 1;
                        hitX = e.x - e.r;
                        hitY = e.y - e.r;
                        fx.burst(Fx.SPARK, hitX, hitY, 6, 260, 160, 0.3f, 3, 0xFFFFC93D, 0);
                        emit(E_CLANG, 0);
                    }
                    break;
                case Entity.STUMP:
                case Entity.SHEET:
                    if (slashed(e) || touch && smasher()) smash(e);
                    else if (touch && !e.passed) {
                        e.passed = true;
                        hurt();
                    } else if (!e.passed && dx < -e.half() - 20) {
                        e.passed = true;
                        if (e.type == Entity.SHEET && p.slideT > 0) dodge(true);
                    }
                    break;
                default:
                    if (e.type == Entity.PENCIL && !e.awake) break;
                    fight(e, touch, dx);
                    break;
            }
        }
    }

    private void fight(Entity e, boolean touch, double dx) {
        if (e.mine) return;
        if (slashed(e)) {
            strike(e);
            return;
        }
        if (touch) {
            boolean above = p.vy > 60 && !p.grounded && p.y - p.vy / 60 <= e.y - e.high() + 24;
            boolean soft = e.type == Entity.ERASER || e.type == Entity.PLANE || e.type == Entity.SNOWMAN
                    || e.type == Entity.CRAB && (p.diving || !jaws(e));
            if (smasher()) {
                kill(e, 1);
            } else if (above && soft && p.mount != Player.KITE) {
                stomps++;
                kill(e, 2);
                p.diving = false;
                p.vy = -690;
                p.airJumps = p.mount == Player.HARE ? 2 : 1;
                p.flipT = 9;
                emit(E_STOMP, e.type);
            } else if (!e.passed) {
                if (p.invuln > 0) return;
                e.passed = true;
                hurt();
            }
            return;
        }
        if (!e.passed && dx < -e.half() - 24) {
            e.passed = true;
            double gap = p.grounded ? 0 : e.y - e.high() - p.y;
            if (p.slideT > 0 && e.low() < 0 || !p.grounded && gap < 60 && gap > -20) dodge(p.slideT > 0);
        }
    }

    /** 贴身躲过去：攒一点无敌槽 */
    private void dodge(boolean slid) {
        if (slid) slides++;
        charge(0.05f);
        comboT = Math.max(comboT, combo > 0 ? 2.4f : 0);
        emit(E_DODGE, slid ? 1 : 0);
    }

    private void strike(Entity e) {
        if (e.type == Entity.BALL) {
            // 打回去：直奔扔它的雪人
            e.mine = true;
            e.vx = p.speed + 1150;
            e.vy = -60;
            reflects++;
            hitX = e.x;
            hitY = e.y;
            bump(5);
            charge(0.03f);
            emit(E_REFLECT, 0);
            return;
        }
        if (e.awake && e.type == Entity.CRAB && e.vx == p.swings) return; // 同一刀只算一次
        e.hp--;
        e.flash = 1;
        if (e.hp > 0) {
            e.vx = p.swings;
            e.awake = true;
            e.vy = 560; // 被打退
            e.t = 0;
            hitX = e.x - 10;
            hitY = e.y - 50;
            emit(E_CLANG, 1);
        } else {
            kill(e, 0);
        }
    }

    static final float THROW = 0.95f; // 雪人每隔多久扔一次

    /** 剪刀张着（朝上）时不能踩 */
    static boolean jaws(Entity e) {
        return e.t % 1.5f > 0.75f;
    }

    private void think(Entity e, float dt, double dx) {
        switch (e.type) {
            case Entity.ERASER: {
                if (dx > 1000) break;
                e.t += dt;
                double hop = e.t % 0.92;
                if (hop < 0.55) e.x -= 95 * dt;
                double g = ter.y(e.x);
                if (ter.gap(e.x - 40)) e.x += 95 * dt;
                e.y = g - Math.max(0, Math.sin(Math.min(1, hop / 0.55) * Math.PI)) * 44;
                break;
            }
            case Entity.PLANE:
                if (dx > 1250) break;
                e.t += dt;
                e.x -= (e.kind == 1 ? 60 : 190) * dt;
                e.y = ter.y(e.x) - e.home + Math.sin(e.t * 3.4 + e.seed * 6) * 9;
                break;
            case Entity.PIN:
                if (dx > 1150) break;
                e.t += dt;
                if (!ter.gap(e.x - 40)) e.x -= 165 * dt;
                e.y = ter.y(e.x);
                break;
            case Entity.PENCIL:
                if (!e.awake) {
                    // 先跟着主角保持距离、画出预警线，然后射过来
                    if (dx < 1150) {
                        if (e.t == 0) emit(E_WARN, 0);
                        e.t += dt;
                        e.x = Math.max(e.x, p.x + 1150);
                        if (e.t > 0.62f) {
                            e.awake = true;
                            e.t = 0;
                        }
                    }
                    e.y = ter.y(e.x) - e.home;
                } else {
                    e.t += dt;
                    e.x -= 640 * dt;
                    double aim = ter.y(e.x) - e.home;
                    e.y += (aim - e.y) * (1 - Math.exp(-9 * dt));
                }
                break;
            case Entity.CRAB:
                if (dx > 1000) break;
                e.t += dt;
                if (e.vy > 0) {
                    e.x += e.vy * dt;
                    e.vy = Math.max(0, e.vy - 1300 * dt);
                }
                e.y = ter.y(e.x);
                break;
            case Entity.SNOWMAN:
                if (dx > 1020 || dx < 220) break;
                e.t += dt;
                if (e.t > THROW) {
                    e.t = 0;
                    Entity b = new Entity(Entity.BALL, e.x - 26, e.y - 62);
                    double eta = Math.max(0.35, (dx - 60) / (p.speed + 330));
                    b.vx = -330;
                    double meet = p.x + p.speed * eta;
                    double want = (ter.gap(meet) ? p.y : ter.y(meet)) - (rng.chance(0.55f) ? 58 : 20);
                    b.vy = (want - b.y) / eta - 0.5 * 620 * eta;
                    b.seed = rng.f();
                    born.add(b);
                }
                break;
            case Entity.BALL: {
                e.t += dt;
                e.vy += (e.mine ? 200 : 620) * dt;
                e.x += e.vx * dt;
                e.y += e.vy * dt;
                if (e.mine) {
                    for (int i = 0; i < ents.size(); i++) {
                        Entity o = ents.get(i);
                        if (o.dead || !o.foe() || o.type == Entity.BALL || o.type == Entity.PENCIL && !o.awake) continue;
                        if (Math.abs(o.x - e.x) < o.half() + 30 && e.y > o.y - o.high() - 46 && e.y < o.y - o.low() + 40) {
                            kill(o, 0);
                            e.dead = true;
                            break;
                        }
                    }
                    if (e.x > p.x + 1500) e.dead = true;
                }
                if (!ter.gap(e.x) && e.y > ter.y(e.x) - 6 || e.t > 4) {
                    e.dead = true;
                    fx.burst(Fx.SNOW, e.x, e.y, 6, 150, 80, 0.35f, 4, 0xFFFFFFFF, 0);
                }
                break;
            }
            default:
                break;
        }
    }

    private void platform(Entity e, float dt) {
        if (e.kind == Entity.LIFT) {
            e.t += dt;
            double y = e.home + Math.sin(e.t * 1.9 + e.seed * 6) * 38;
            if (p.roof == e) p.y += y - e.y;
            e.y = y;
        } else if (e.kind == Entity.CRUMBLE && e.awake) {
            e.t += dt;
            if (!e.dead && e.t > 0.55f) {
                e.dead = true;
                fx.burst(Fx.DEBRIS, (e.x + e.x2) / 2, e.y + 8, 12, 220, 80, 0.8f, 7, 0xFFC48D55, 0);
            }
            if (e.dead) e.y += 700 * dt * Math.min(1, e.t - 0.4f);
        }
    }

    private void pick(Entity e) {
        e.dead = true;
        if (e.kind == Entity.HEART) p.hp = Math.min(Player.HP, p.hp + 1);
        else if (e.kind == Entity.SHIELD) shield = true;
        else if (boost <= 0) meter = 1;
        fx.burst(Fx.STAR, e.x, e.y, 12, 240, 0, 0.6f, 6, 0xFFFFFFFF, (float) p.speed * 0.8f);
        emit(E_POWER, e.kind);
    }

    private void prune() {
        double limit = p.x - 1500;
        for (int i = ents.size() - 1; i >= 0; i--) {
            Entity e = ents.get(i);
            if (e.right() < limit || e.dead && e.type != Entity.PLAT && e != p.roof) ents.remove(i);
        }
    }

    private void report(int type, int value, boolean add) {
        int slot = missions.report(type, value, add);
        if (slot >= 0) emit(E_MISSION, slot);
    }

    private void reportMissions() {
        report(Missions.DIST, meters(), false);
        report(Missions.KILLS, kills, false);
        report(Missions.COMBO, combo, false);
        report(Missions.SLIDE, slides, false);
        report(Missions.STOMP, stomps, false);
        report(Missions.REFLECT, reflects, false);
        report(Missions.GRIND, (int) grindTime, false);
        report(Missions.BOOST, boosts, false);
        report(Missions.GAP, gaps, false);
        report(Missions.ROOF, roofs, false);
        for (int k = 1; k <= 4; k++) report(Missions.RIDE + k - 1, (int) (rideDist[k] / UPM), false);
        report(Missions.KINDS, Integer.bitCount(kindsMask), false);
    }

    static double wrap(double a) {
        double tau = Math.PI * 2;
        a %= tau;
        if (a > Math.PI) a -= tau;
        if (a < -Math.PI) a += tau;
        return a;
    }
}
