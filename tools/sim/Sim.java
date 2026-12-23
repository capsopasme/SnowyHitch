import io.github.capsopasme.snowyhitch.game.*;
import java.util.*;

/** 无界面跑很多局：检查不会算出坏数值、人不会穿地、关卡都能过，并看看难度分布。CI 里也会跑。 */
public class Sim {
    static final class Mem implements Store {
        final Map<String, Integer> m = new HashMap<>();

        public int get(String k, int d) {
            return m.getOrDefault(k, d);
        }

        public void put(String k, int v) {
            m.put(k, v);
        }
    }

    static int failures;

    static void check(boolean ok, String msg) {
        if (!ok && failures++ < 25) System.out.println("FAIL " + msg);
    }

    static final float DT = 1f / 120;

    static World fresh(int[] ev) {
        World w = new World(new Mem(), (e, a) -> ev[e]++);
        w.reset(42);
        w.start();
        steps(w, 200);
        return w;
    }

    /** 走 n 步，同时清掉关卡自带的东西，只留 keep */
    static void steps(World w, int n, Entity... keep) {
        List<Entity> k = Arrays.asList(keep);
        for (int i = 0; i < n; i++) {
            w.ents.removeIf(e -> !k.contains(e) && e.type != Entity.BALL);
            w.step(DT);
        }
    }

    static Entity put(World w, int type, double dx) {
        double x = w.p.x + dx;
        Entity e = new Entity(type, x, w.ter.y(x));
        e.r = 25;
        e.seed = 0.4f;
        if (type == Entity.PLANE) {
            e.home = 72;
            e.y -= 72;
        }
        if (type == Entity.CRAB) e.hp = 2;
        w.ents.add(e);
        return e;
    }

    static void ride(World w, int kind) {
        w.p.mount = kind;
        w.p.mountT = 99;
        w.p.airJumps = kind == Player.HARE ? 2 : 1;
    }

    static void ground(World w) {
        for (int i = 0; i < 600 && !w.p.grounded && !w.over; i++) steps(w, 1);
    }

    static void mechanics() {
        int[] ev = new int[World.EVENTS];
        World w = fresh(ev);
        double peak = 0;
        w.jump();
        for (int i = 0; i < 60; i++) {
            steps(w, 1);
            peak = Math.max(peak, w.ter.y(w.p.x) - w.p.y);
        }
        check(peak > 115 && peak < 190, "单跳高度 " + peak);
        w.jump();
        check(ev[World.E_AIRJUMP] == 1, "二段跳");
        steps(w, 5);
        w.jump();
        check(ev[World.E_AIRJUMP] == 1, "没有第三段跳");
        ground(w);

        // 滑铲：能从纸下面过去，站着就会撞上
        for (int mode = 0; mode < 2; mode++) {
            ev = new int[World.EVENTS];
            w = fresh(ev);
            Entity s = put(w, Entity.SHEET, 260);
            for (int i = 0; i < 200 && w.p.x < s.x + 120; i++) {
                if (mode == 0 && s.x - w.p.x < 130 && w.p.slideT <= 0 && s.x - w.p.x > 80) w.down();
                steps(w, 1, s);
            }
            if (mode == 0) check(ev[World.E_HURT] == 0 && w.slides == 1, "滑铲过画纸 受伤" + ev[World.E_HURT] + " 计数" + w.slides);
            else check(ev[World.E_HURT] == 1 && w.p.hp == Player.HP - 1, "站着撞画纸掉一颗心");
        }
        // 斩击
        for (int type : new int[]{Entity.ERASER, Entity.PLANE, Entity.PIN, Entity.SNOWMAN, Entity.SHEET, Entity.STUMP}) {
            ev = new int[World.EVENTS];
            w = fresh(ev);
            Entity e = put(w, type, 240);
            for (int i = 0; i < 200 && !e.dead && w.p.hurtT > 1; i++) {
                if (e.x - w.p.x < 150) w.attack();
                steps(w, 1, e);
            }
            check(e.dead && ev[World.E_HURT] == 0, "斩击 类型" + type + " 死" + e.dead + " 受伤" + ev[World.E_HURT]);
        }
        // 剪刀蟹要两刀
        ev = new int[World.EVENTS];
        w = fresh(ev);
        Entity crab = put(w, Entity.CRAB, 260);
        for (int i = 0; i < 300 && !crab.dead; i++) {
            if (crab.x - w.p.x < 160) w.attack();
            steps(w, 1, crab);
        }
        check(crab.dead && ev[World.E_CLANG] == 1 && ev[World.E_HURT] == 0, "剪刀蟹两刀 弹" + ev[World.E_CLANG] + " 受伤" + ev[World.E_HURT]);
        // 岩石斩不动
        ev = new int[World.EVENTS];
        w = fresh(ev);
        Entity rock = put(w, Entity.ROCK, 200);
        for (int i = 0; i < 120; i++) {
            if (rock.x - w.p.x < 130) w.attack();
            steps(w, 1, rock);
        }
        check(!rock.dead && ev[World.E_HURT] == 1, "岩石只能跳");
        // 踩
        ev = new int[World.EVENTS];
        w = fresh(ev);
        w.jump();
        steps(w, 50);
        Entity er = put(w, Entity.ERASER, w.p.vx * 0.33 + 20);
        for (int i = 0; i < 120 && !er.dead && !w.p.grounded; i++) steps(w, 1, er);
        check(er.dead && ev[World.E_STOMP] == 1 && w.p.vy < 0, "踩扁并弹起 死" + er.dead + " " + ev[World.E_STOMP]);
        // 打回雪球
        ev = new int[World.EVENTS];
        w = fresh(ev);
        Entity man = put(w, Entity.SNOWMAN, 1000);
        man.t = 0.6f;
        boolean back = false;
        for (int i = 0; i < 400 && !man.dead; i++) {
            for (Entity e : w.ents) if (e.type == Entity.BALL && !e.mine && e.x - w.p.x < 150) w.attack();
            back |= w.reflects > 0;
            steps(w, 1, man);
        }
        check(back, "雪球打得回去");
        // 护盾
        ev = new int[World.EVENTS];
        w = fresh(ev);
        w.shield = true;
        rock = put(w, Entity.ROCK, 60);
        steps(w, 40, rock);
        check(!w.shield && w.p.hp == Player.HP && ev[World.E_SHIELD] == 1, "护盾挡一次");
        // 下劈
        ev = new int[World.EVENTS];
        w = fresh(ev);
        w.jump();
        steps(w, 30);
        w.down();
        int n = 0;
        while (!w.p.grounded && n++ < 200) steps(w, 1);
        check(n < 40 && w.p.slideT > 0, "下劈很快落地并滑出 " + n);
        // 滑索
        ev = new int[World.EVENTS];
        w = fresh(ev);
        Entity f = new Entity(Entity.FLAGS, w.p.x - 50, 0);
        f.x2 = f.x + 1300;
        f.y = w.ter.y(f.x) - 160;
        f.y2 = w.ter.y(f.x2) - 160;
        w.ents.add(f);
        w.p.grounded = false;
        w.p.y = f.lineY(w.p.x) - 4;
        w.p.vy = 300;
        steps(w, 20, f);
        check(w.p.line == f && ev[World.E_GRIND] == 1, "彩旗索滑行");
        steps(w, 260, f);
        check(w.p.line == null && !w.over, "彩旗索末端离开");
        // 坐骑
        ev = new int[World.EVENTS];
        w = fresh(ev);
        ride(w, Player.YAK);
        w.jump();
        steps(w, 20);
        w.down();
        ground(w);
        check(ev[World.E_QUAKE] == 1, "牦牛震地");
        ev = new int[World.EVENTS];
        w = fresh(ev);
        ride(w, Player.HARE);
        w.jump();
        for (int k = 0; k < 4; k++) {
            steps(w, 14);
            w.jump();
        }
        check(ev[World.E_AIRJUMP] == 2, "雪兔三段跳 " + ev[World.E_AIRJUMP]);
        ev = new int[World.EVENTS];
        w = fresh(ev);
        ride(w, Player.KITE);
        w.p.grounded = false;
        w.steer(-200);
        steps(w, 160);
        check(w.ter.y(w.p.x) - w.p.y > 330, "风筝往上拖 " + (w.ter.y(w.p.x) - w.p.y));
        w.steer(400);
        steps(w, 160);
        check(w.ter.y(w.p.x) - w.p.y < 120, "风筝往下拖 " + (w.ter.y(w.p.x) - w.p.y));
        // 掉缝：扣心并送到对岸；最后一颗心就结束
        for (int hp = 3; hp >= 1; hp -= 2) {
            ev = new int[World.EVENTS];
            w = fresh(ev);
            w.p.hp = hp;
            for (int i = 0; i < 120 * 60 && ev[World.E_FALL] == 0 && !w.over; i++) steps(w, 1);
            if (hp == 3) check(ev[World.E_FALL] == 1 && w.p.hp == 2 && w.p.grounded && !w.ter.gap(w.p.x), "掉缝后回到对岸");
            else check(w.over && w.fell, "最后一颗心掉缝结束");
        }
    }

    static Game.Platform mute() {
        return new Game.Platform() {
            public void sfx(int id, float v, float r) {}

            public void haptic(int s) {}

            public void loop(float a) {}

            public void music(int l) {}
        };
    }

    static void tap(Game g, float x, float y) {
        g.down(0, x, y);
        g.up(0, x, y);
    }

    /** 界面流转与手势识别 */
    static void screens() throws Exception {
        Mem store = new Mem();
        Game g = new Game(store, mute(), 1, Assets.bake(name -> new Tex(name, 1, 1)));
        g.resize(1600, 0, 0);
        Gfx none = (Gfx) java.lang.reflect.Proxy.newProxyInstance(Sim.class.getClassLoader(), new Class<?>[]{Gfx.class},
                (o, me, a) -> me.getReturnType() == float.class ? (Object) 40f : null);
        for (int i = 0; i < 60; i++) g.update(DT);
        g.render(none);
        tap(g, 1600 * 0.695f, 352);
        check(g.screen == Game.PLAY, "点开始进入游戏");
        for (int i = 0; i < 60; i++) g.update(DT);
        g.render(none);
        // 上滑 = 跳；同一根手指反向 = 下劈
        g.down(3, 500, 500);
        g.move(3, 502, 460);
        check(!g.world.p.grounded, "上滑起跳");
        for (int i = 0; i < 12; i++) g.update(DT);
        g.move(3, 502, 380);
        check(g.world.p.airJumps == 1, "一次长滑不会误触二段跳");
        g.move(3, 502, 430);
        check(g.world.p.diving, "不抬手反向下滑 = 下劈");
        g.up(3, 502, 430);
        for (int i = 0; i < 120; i++) g.update(DT);
        g.world.p.swing = -1;
        tap(g, 900, 400);
        check(g.world.p.swing == 0, "点按斩击");
        for (int i = 0; i < 60; i++) g.update(DT);
        g.down(1, 500, 300);
        g.move(1, 505, 340);
        check(g.world.p.slideT > 0, "下滑滑铲");
        g.up(1, 505, 340);
        for (int i = 0; i < 120; i++) g.update(DT);
        g.down(2, 500, 400);
        g.up(2, 505, 300);
        check(!g.world.p.grounded, "快速轻扫（没有移动事件）也算上滑");
        for (int i = 0; i < 120; i++) g.update(DT);
        check(g.back() && g.screen == Game.PAUSE, "返回键暂停");
        for (int i = 0; i < 60; i++) g.update(DT);
        g.render(none);
        check(g.back() && g.screen == Game.PLAY, "返回键继续");
        for (int i = 0; i < 120 * 200 && g.screen != Game.OVER; i++) g.update(DT);
        check(g.screen == Game.OVER && store.get("best2", 0) > 0, "不操作会输并记录最远距离");
        for (int i = 0; i < 160; i++) g.update(DT);
        g.render(none);
        check(g.back() && g.screen == Game.TITLE, "结算页返回标题");
        check(!g.back(), "标题页返回键退出");
    }

    public static void main(String[] args) throws Exception {
        mechanics();
        screens();
        System.out.println("机制测试：" + (failures == 0 ? "通过" : failures + " 项失败"));
        int runs = args.length > 0 ? Integer.parseInt(args[0]) : 40;
        String[] names = {"新手", "一般", "熟练", "不失手"};
        double[] react = {0.24, 0.27, 0.3, 0.3}, slip = {0.2, 0.09, 0.035, 0};
        for (int level = 0; level < 4; level++) {
            int[] dist = new int[runs];
            long kills = 0, boosts = 0, mounts = 0, hurts = 0, falls = 0, gaps = 0, unfinished = 0, combo = 0;
            double seconds = 0;
            int[] kinds = new int[5], by = new int[16];
            Mem store = new Mem();
            for (int r = 0; r < runs; r++) {
                final int[] ev = new int[World.EVENTS];
                World w = new World(store, (e, a) -> {
                    ev[e]++;
                    if (e == World.E_MOUNT) kinds[a]++;
                });
                w.reset(1000 + r * 7919L + level);
                w.start();
                Bot bot = new Bot(w, 5 + r, react[level], slip[level]);
                int steps = 0;
                while (!w.over && steps < 120 * 420) {
                    bot.step(DT);
                    int before = ev[World.E_HURT];
                    w.step(DT);
                    if (ev[World.E_HURT] > before) {
                        Entity c = null;
                        for (Entity e : w.ents) if (!e.wide() && !e.dead && e.passed && (c == null || Math.abs(e.x - w.p.x) < Math.abs(c.x - w.p.x))) c = e;
                        by[c == null ? 15 : c.type]++;
                    }
                    steps++;
                    Player p = w.p;
                    check(!Double.isNaN(p.x + p.y + p.vx + p.vy + p.ang), "NaN 局 " + r);
                    if (!w.over && !w.ter.gap(p.x) && p.roof == null && p.line == null) {
                        check(p.y <= w.ter.y(p.x) + 4, "穿地 " + (p.y - w.ter.y(p.x)) + " 局 " + r + " 米 " + w.meters());
                    }
                    check(w.ents.size() < 400, "物件没回收 " + w.ents.size());
                }
                if (!w.over) unfinished++;
                dist[r] = w.meters();
                seconds += w.time;
                kills += w.kills;
                boosts += w.boosts;
                mounts += ev[World.E_MOUNT];
                hurts += ev[World.E_HURT];
                falls += ev[World.E_FALL] + (w.fell ? 1 : 0);
                gaps += w.gaps;
                combo += w.bestCombo;
                w.missions.endRun();
            }
            Arrays.sort(dist);
            double n = runs;
            System.out.printf("%s: 距离 %d / 中位 %d / p90 %d / 最远 %d 米, 平均 %.0f 秒 | 每局 击败 %.1f 最高连击 %.1f 冲刺 %.1f 坐骑 %.1f 受伤 %.1f "
                            + "掉缝 %.1f 过缝 %.1f | 跑满 %d | 坐骑 %s | 被什么伤到 %s | 任务 %d%n",
                    names[level], dist[0], dist[runs / 2], dist[runs * 9 / 10], dist[runs - 1], seconds / n, kills / n, combo / n,
                    boosts / n, mounts / n, hurts / n, falls / n, gaps / n, unfinished, Arrays.toString(kinds), Arrays.toString(by),
                    store.get("m_done", 0));
            if (level == 3) check(dist[runs / 2] > 1500, "不失手的机器人也走不远，说明关卡有过不去的地方");
        }
        if (failures > 0) {
            System.out.println("failures: " + failures);
            System.exit(1);
        }
    }
}
