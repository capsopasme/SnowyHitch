import io.github.capsopasme.snowyhitch.game.*;
import java.util.*;

/** 无界面跑很多局：检查不会算出坏数值、人不会穿地，并看看难度分布。CI 里也会跑。 */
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
        if (!ok && failures++ < 20) System.out.println("FAIL " + msg);
    }

    // ---------------------------------------------------------------- 针对性测试

    static World fresh(int[] ev) {
        World w = new World(new Mem(), (e, a) -> ev[e]++);
        w.reset(42);
        w.start();
        for (int i = 0; i < 240; i++) w.step(1f / 120);
        w.ents.clear(); // 清掉障碍，只测机制本身
        return w;
    }

    static void steps(World w, int n) {
        for (int i = 0; i < n; i++) {
            w.step(1f / 120);
            w.ents.removeIf(e -> e.type != Entity.FLAGS);
        }
    }

    static void untilGround(World w) {
        for (int i = 0; i < 600 && !w.p.grounded && !w.over; i++) steps(w, 1);
    }

    static void ride(World w, int kind) {
        w.p.mount = kind;
        w.p.mountT = Player.MOUNT_TIME[kind];
        w.p.airJumps = kind == Player.HARE ? 2 : 0;
    }

    static void mechanics() {
        int[] ev = new int[20];
        World w = fresh(ev);
        w.press();
        for (int i = 0; i < 240 && Math.abs(w.p.spun) < Math.PI * 2 - 0.4; i++) steps(w, 1);
        w.release();
        untilGround(w);
        check(w.flips == 1 && ev[World.E_CRASH] == 0, "后空翻 flips=" + w.flips + " crash=" + ev[World.E_CRASH]);

        ev = new int[20];
        w = fresh(ev);
        w.press();
        steps(w, 2);
        w.release();
        untilGround(w);
        check(w.p.grounded && ev[World.E_CRASH] == 0 && w.flips == 0, "轻点只跳不翻");

        ev = new int[20];
        w = fresh(ev);
        ride(w, Player.YAK);
        w.press();
        steps(w, 30);
        untilGround(w);
        check(w.stomps == 1, "牦牛震地 stomps=" + w.stomps);

        ev = new int[20];
        w = fresh(ev);
        ride(w, Player.WOK);
        w.press();
        steps(w, 75);
        w.release();
        untilGround(w);
        check(ev[World.E_FLIP] == 1 && ev[World.E_DISMOUNT] == 0, "铁锅打旋 " + ev[World.E_FLIP]);

        ev = new int[20];
        w = fresh(ev);
        ride(w, Player.HARE);
        for (int k = 0; k < 4; k++) {
            w.press();
            w.release();
            steps(w, 20);
        }
        check(ev[World.E_AIRJUMP] == 2, "雪兔二段跳 " + ev[World.E_AIRJUMP]);

        ev = new int[20];
        w = fresh(ev);
        ride(w, Player.KITE);
        w.p.grounded = false;
        double before = w.ter.y(w.p.x) - w.p.y;
        w.press();
        steps(w, 90);
        check(w.ter.y(w.p.x) - w.p.y > before + 100, "风筝上升");
        w.release();
        steps(w, 120 * 9);
        check(w.p.mount == Player.NONE && !w.over, "风筝到点落地");
        untilGround(w);
        check(ev[World.E_CRASH] == 0, "风筝结束不摔");

        ev = new int[20];
        w = fresh(ev);
        Entity f = new Entity(Entity.FLAGS, w.p.x - 50, 0);
        f.x2 = f.x + 1200;
        f.y = w.ter.y(f.x) - 160;
        f.y2 = w.ter.y(f.x2) - 160;
        w.ents.add(f);
        w.p.grounded = false;
        w.p.y = f.lineY(w.p.x) - 4;
        w.p.vy = 350; // 要比绳子本身下降得快
        w.p.vx = 800;
        w.p.ang = w.ter.angle(w.p.x);
        steps(w, 30);
        check(w.p.line == f && ev[World.E_GRIND] == 1, "彩旗索滑行");
        steps(w, 240);
        check(w.p.line == null && !w.over, "彩旗索末端离开");

        ev = new int[20];
        w = fresh(ev);
        w.shield = true;
        Entity rock = new Entity(Entity.ROCK, w.p.x + 40, w.ter.y(w.p.x + 40));
        rock.r = 26;
        w.ents.add(rock);
        for (int i = 0; i < 30; i++) w.step(1f / 120);
        check(!w.shield && ev[World.E_CRASH] == 0 && ev[World.E_SHIELD] == 1, "护身铃挡一次");

        // 摔倒：速度连续地掉下来、身体不在物理层里打转，之后能重新站起
        ev = new int[20];
        w = fresh(ev);
        Entity log = new Entity(Entity.ROCK, w.p.x + 40, w.ter.y(w.p.x + 40));
        log.r = 26;
        w.ents.add(log);
        double prev = w.p.speed, worst = 0, start = 0;
        for (int i = 0; i < 200; i++) {
            w.step(1f / 120);
            if (start == 0 && w.p.tumble > 0) start = prev;
            if (w.p.tumble > 0) {
                worst = Math.max(worst, prev - w.p.speed);
                double off = Math.abs(Math.IEEEremainder(w.p.ang - w.ter.angle(w.p.x), Math.PI * 2));
                if (w.p.grounded) check(off < 0.6, "摔倒时朝向偏离坡面 " + off);
            }
            prev = w.p.speed;
        }
        check(ev[World.E_CRASH] == 1 && start > 500, "撞石头会摔");
        check(worst < start * 0.12, "摔倒掉速过猛 " + worst + " / " + start);
        check(w.p.tumble <= 0 && w.p.speed >= 500, "爬起来后恢复速度 " + w.p.speed);

        // 掉进裂缝：没有坐骑就结束，有坐骑会被弹上来
        for (int kind : new int[]{Player.NONE, Player.HARE}) {
            ev = new int[20];
            w = fresh(ev);
            double gx = w.p.x;
            while (!w.ter.gap(gx)) {
                gx += 10;
                if (gx > w.ter.endX() - 100) {
                    w.p.x = gx - 200;
                    w.p.y = w.ter.y(w.p.x);
                    w.ax = w.p.x - 1500;
                    w.step(1f / 120);
                }
            }
            ride(w, kind);
            w.p.grounded = false;
            w.p.x = gx + 20;
            w.p.y = w.ter.y(w.p.x) + 160;
            w.p.vy = 300;
            w.p.vx = 500;
            w.ax = w.p.x - 1500;
            w.step(1f / 120);
            if (kind == Player.NONE) check(w.over && w.fellInCrevasse, "掉进裂缝结束");
            else check(!w.over && w.p.vy < -900, "坐骑把人弹上来");
        }

        // 界面流转：开始 → 暂停 → 继续 → 被追上 → 结算 → 再来一次
        Mem store = new Mem();
        Game.Platform mute = new Game.Platform() {
            public void sfx(int id, float v, float r) {}

            public void haptic(int s) {}

            public void loops(float a, float b) {}

            public void music(int l) {}
        };
        Game g = new Game(store, mute, 1, Assets.bake());
        g.resize(1600, 0, 0);
        for (int i = 0; i < 60; i++) g.update(1f / 120);
        g.down(800, 400);
        g.up();
        check(g.screen == Game.PLAY, "点一下开始");
        for (int i = 0; i < 120; i++) g.update(1f / 120);
        check(g.back() && g.screen == Game.PAUSE, "返回键暂停");
        check(g.back() && g.screen == Game.PLAY, "返回键继续");
        for (int i = 0; i < 120 * 200 && g.screen != Game.OVER; i++) g.update(1f / 120);
        check(g.screen == Game.OVER && store.get("best", 0) > 0, "不操作会被追上并记录最远距离");
        check(g.back() && g.screen == Game.TITLE, "结算页返回山顶");
        check(!g.back(), "标题页返回键退出");
    }

    public static void main(String[] args) {
        mechanics();
        System.out.println("机制测试：" + (failures == 0 ? "通过" : failures + " 项失败"));
        int runs = args.length > 0 ? Integer.parseInt(args[0]) : 40;
        String[] names = {"新手", "一般", "熟练"};
        double[] react = {0.16, 0.24, 0.30};
        float[] flip = {0.3f, 0.55f, 0.85f};
        for (int level = 0; level < 3; level++) {
            int[] dist = new int[runs];
            long flips = 0, boosts = 0, mounts = 0, crashes = 0, gapDeaths = 0, smashed = 0, bells = 0, crev = 0,
                    unfinished = 0, roofs = 0, perfects = 0;
            double seconds = 0;
            int[] mountKinds = new int[5];
            Mem store = new Mem();
            for (int r = 0; r < runs; r++) {
                final int[] ev = new int[20];
                final int[] kinds = mountKinds;
                World w = new World(store, (e, a) -> {
                    ev[e]++;
                    if (e == World.E_MOUNT) kinds[a]++;
                });
                w.reset(1000 + r * 7919L + level);
                w.start();
                Bot bot = new Bot(w, 5 + r, react[level], flip[level]);
                int steps = 0;
                while (!w.over && steps < 120 * 600) {
                    bot.step();
                    w.step(1f / 120);
                    steps++;
                    Player p = w.p;
                    check(!Double.isNaN(p.x + p.y + p.vx + p.vy + p.ang + w.ax), "NaN seed " + r);
                    if (!w.over && !w.ter.gap(p.x) && p.roof == null && p.line == null) {
                        check(p.y <= w.ter.y(p.x) + 3, "below ground " + (p.y - w.ter.y(p.x)) + " seed " + r + " lv " + level
                                + " m " + w.meters() + " grounded " + p.grounded + " mount " + p.mount);
                    }
                    check(w.ents.size() < 900, "entity leak " + w.ents.size());
                }
                if (!w.over) unfinished++;
                dist[r] = w.meters();
                seconds += w.time;
                flips += w.flips;
                boosts += w.boosts;
                mounts += ev[World.E_MOUNT];
                crashes += ev[World.E_CRASH];
                smashed += w.smashed + w.snowmen;
                bells += w.bells;
                crev += w.crevasses;
                roofs += w.roofs;
                perfects += w.perfects;
                if (w.fellInCrevasse) gapDeaths++;
                w.missions.endRun();
            }
            Arrays.sort(dist);
            System.out.printf("%s: 距离 min %d / 中位 %d / p90 %d / max %d 米, 平均 %.0f 秒 | 每局 翻 %.1f 冲刺 %.1f 坐骑 %.1f 摔 %.1f "
                            + "撞碎 %.1f 铃铛 %.0f 裂缝 %.1f 屋顶 %.1f 完美 %.1f | 掉缝 %d 跑满 %d | 坐骑分布 %s | 任务完成 %d%n",
                    names[level], dist[0], dist[runs / 2], dist[runs * 9 / 10], dist[runs - 1], seconds / runs,
                    flips / (double) runs, boosts / (double) runs, mounts / (double) runs, crashes / (double) runs,
                    smashed / (double) runs, bells / (double) runs, crev / (double) runs, roofs / (double) runs,
                    perfects / (double) runs, gapDeaths, unfinished, Arrays.toString(mountKinds),
                    store.get("m_done", 0));
        }
        if (failures > 0) {
            System.out.println("failures: " + failures);
            System.exit(1);
        }
    }
}
