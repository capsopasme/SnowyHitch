import io.github.capsopasme.snowyhitch.game.*;
import java.io.*;
import java.util.function.BooleanSupplier;

/**
 * 摆出各种场面并录下画面。
 * 用法：java -cp 类目录 Shots frames.bin [只要名字含这个串的画面] && ./render.py frames.bin 输出目录
 */
public class Shots {
    static final float W = 1600;

    static final class Silent implements Game.Platform {
        public void sfx(int id, float v, float r) {}

        public void haptic(int s) {}

        public void loops(float a, float b) {}

        public void music(int l) {}
    }

    static Assets assets;
    static RecordGfx gfx;
    static String only = "";

    static final class Run {
        final Sim.Mem store = new Sim.Mem();
        final Game game;
        final World w;
        final Bot bot;

        Run(long seed) {
            game = new Game(store, new Silent(), seed, assets);
            game.resize(W, 0, 0);
            w = game.world;
            bot = new Bot(w, seed, 0.28, 0.7f);
        }

        Run start() {
            frames(40, false);
            game.down(800, 400);
            game.up();
            return this;
        }

        void frames(int n, boolean play) {
            for (int i = 0; i < n; i++) {
                if (play) bot.step();
                game.update(1f / 120);
            }
        }

        boolean until(BooleanSupplier c, int max) {
            for (int i = 0; i < max; i++) {
                bot.step();
                game.update(1f / 120);
                if (c.getAsBoolean()) return true;
                if (w.over) return false;
            }
            return false;
        }

        void shot(String name) {
            if (!name.contains(only)) return;
            game.render(gfx);
            gfx.end(name);
        }

        /** 清掉周围东西、等人落稳，方便摆拍 */
        void settle() {
            w.release();
            for (int i = 0; i < 600; i++) {
                w.ents.removeIf(e -> e.x > w.p.x - 100 && e.x < w.p.x + 2500);
                w.ax = w.p.x - 1100;
                game.update(1f / 120);
                if (w.p.grounded && i > 150) break;
            }
        }

        void clear(int n) {
            for (int i = 0; i < n; i++) {
                w.ents.removeIf(e -> e.x > w.p.x - 100 && e.x < w.p.x + 2500 && e.type != Entity.BELL);
                game.update(1f / 120);
            }
        }

        void ride(int kind) {
            w.p.mount = kind;
            w.p.mountT = Player.MOUNT_TIME[kind];
            w.p.airJumps = 2;
            game.event(World.E_MOUNT, kind);
        }

        Entity add(int type, double dx, float r) {
            double x = w.p.x + dx;
            Entity e = new Entity(type, x, w.ter.y(x));
            e.r = r;
            e.seed = 0.4f;
            w.ents.add(e);
            return e;
        }

        void meters(int m) {
            w.startX = w.p.x - m * World.UPM;
        }
    }

    public static void main(String[] args) throws Exception {
        if (args.length > 1) only = args[1];
        DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(args[0])));
        out.writeInt((int) W);
        assets = Assets.bake(name -> new io.github.capsopasme.snowyhitch.game.Tex(name, 1, 1));
        gfx = new RecordGfx(out);

        Run a = new Run(7);
        a.frames(200, false);
        a.shot("01-title");
        a.start();
        a.frames(120 * 6, true);
        a.shot("02-play");
        a.w.p.mount = Player.NONE;
        a.settle();
        a.clear(60);
        a.shot("02b-ride");
        a.w.press();
        a.clear(30);
        a.shot("03a-jump");
        a.clear(26);
        a.shot("03b-flip");
        a.w.release();
        a.clear(70);
        a.shot("03c-fall");

        Run c = new Run(11).start();
        c.frames(120 * 5, true);
        c.w.p.mount = Player.NONE;
        c.settle();
        c.add(Entity.ROCK, 46, 28);
        for (int i = 0; i < 200 && c.w.p.tumble <= 0; i++) c.game.update(1f / 120);
        int[] at = {3, 20, 40, 66, 100, 128};
        int done = 0;
        for (int i = 0; i < at.length; i++) {
            c.clear(at[i] - done);
            done = at[i];
            c.shot("04-crash-" + (char) ('a' + i));
        }

        Run m = new Run(5).start();
        m.frames(120 * 5, true);
        m.settle();
        m.ride(Player.YAK);
        m.clear(100);
        m.shot("05a-yak");
        m.w.press();
        for (int i = 0; i < 300 && m.w.stomps == 0; i++) m.clear(1);
        m.w.release();
        m.clear(14);
        m.shot("05b-stomp");
        m.clear(300);
        m.ride(Player.HARE);
        m.clear(120);
        m.shot("05c-hare");
        m.ride(Player.WOK);
        m.clear(150);
        m.shot("05d-wok");
        m.ride(Player.KITE);
        m.w.p.grounded = false;
        m.w.p.vy = -500;
        m.w.press();
        m.clear(90);
        m.shot("05e-kite");

        Run s = new Run(13).start();
        s.frames(120 * 4, true);
        s.meters(900);
        s.w.shield = true;
        s.w.magnet = 8;
        s.settle();
        s.add(Entity.STUMP, 420, 24);
        s.add(Entity.SNOWMAN, 560, 26);
        Entity mt = s.add(Entity.MOUNT, 700, 30);
        mt.kind = Player.HARE;
        Entity pw = s.add(Entity.POWER, 330, 20);
        pw.y -= 150;
        pw.kind = Entity.SOUP;
        for (int i = 0; i < 8; i++) {
            Entity bell = s.add(Entity.BELL, 150 + i * 60, 14);
            bell.y -= 90 + 60 * Math.sin(i * 0.45);
        }
        s.game.update(1f / 120);
        s.shot("06-items");

        Run k = new Run(3).start();
        k.meters(1650);
        boolean cabin = k.until(() -> k.w.ents.stream().anyMatch(e -> e.type == Entity.CABIN && !e.dead
                && e.x - k.w.p.x > 250 && e.x - k.w.p.x < 380), 120 * 90);
        if (cabin) k.shot("07-cabin");
        Run f = new Run(21).start();
        f.meters(100);
        if (f.until(() -> f.w.ents.stream().anyMatch(e -> e.type == Entity.FLAGS && !e.dead
                && e.x - f.w.p.x > 100 && e.x - f.w.p.x < 240), 120 * 120)) f.shot("08-flags");
        Run v = new Run(9).start();
        v.meters(200);
        if (v.until(() -> v.w.ter.gap(v.w.p.x + 330), 120 * 120)) v.shot("09-crevasse");

        Run q = new Run(17).start();
        q.frames(120 * 6, true);
        q.meters(120);
        q.settle();
        q.w.p.mount = Player.NONE;
        for (int i = 0; i < 150; i++) {
            q.w.ax = q.w.p.x - 230;
            q.frames(1, false);
        }
        q.shot("10-avalanche");
        q.game.pause();
        q.frames(60, false);
        q.shot("11-pause");
        q.game.back();
        q.w.p.mount = Player.NONE; // 下了坐骑、没有护身，让雪崩追上
        q.w.shield = false;
        q.w.boost = 0;
        q.w.ax = q.w.p.x - 50;
        for (int i = 0; i < 1000 && !(q.w.over && q.w.overT > 0.45f); i++) q.game.update(1f / 120);
        q.shot("12a-caught");
        for (int i = 0; i < 1000 && !(q.w.overT > 1.0f); i++) q.game.update(1f / 120);
        q.shot("12b-bloom");
        for (int i = 0; i < 1000 && q.game.screen != Game.OVER; i++) q.game.update(1f / 120);
        q.frames(100, false);
        q.shot("12c-over");

        Run n = new Run(31).start();
        n.frames(120 * 5, true);
        n.meters(2300);
        n.settle();
        n.w.ax = n.w.p.x - 600;
        n.add(Entity.ROCK, 520, 28);
        for (int i = 0; i < 10; i++) {
            Entity bell = n.add(Entity.BELL, 120 + i * 55, 14);
            bell.y -= 100;
        }
        n.game.update(1f / 120);
        n.shot("13-night");

        // 开局第一道铃铛弧线，照着它起跳
        Run g1 = new Run(4).start();
        g1.until(() -> g1.w.p.x > 930, 120 * 20);
        g1.w.release();
        g1.shot("14a-arc");
        g1.until(() -> g1.w.p.x > 1148, 120 * 5);
        g1.w.press();
        g1.game.update(1f / 120);
        g1.w.release();
        for (int i = 0; i < 70; i++) g1.game.update(1f / 120);
        g1.shot("14b-arc");

        // 深崖
        Run d = new Run(23).start();
        d.meters(400);
        if (d.until(() -> {
            double near = d.w.ter.ledge(d.w.p.x + 260, d.w.p.x + 340);
            return near > 0 && d.w.ter.y(near) - d.w.ter.y(near - 0.01) > 150;
        }, 120 * 200)) {
            d.shot("15a-cliff");
            double lip = d.w.ter.ledge(d.w.p.x, d.w.p.x + 500);
            d.until(() -> d.w.p.x > lip + 160, 120 * 5);
            d.shot("15b-drop");
        }

        out.close();
    }
}
