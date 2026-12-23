import io.github.capsopasme.snowyhitch.game.*;
import java.io.*;
import java.util.function.BooleanSupplier;

/**
 * 摆出各种场面并录下画面。
 * 用法：java -cp 类目录 Shots frames.bin [只要名字含这个串的画面]
 *       java -cp 类目录 Shots frames.bin film 秒数 种子   连续录一段试玩（每秒 60 帧）
 * 然后 ./render.py frames.bin 输出目录 [缩放]
 */
public class Shots {
    static final float W = 1600, DT = 1f / 120;

    static Assets assets;
    static RecordGfx gfx;
    static String only = "";

    static final class Run {
        final Sim.Mem store = new Sim.Mem();
        final Game game;
        final World w;
        final Bot bot;

        Run(long seed) {
            this(seed, 9); // 默认不出新手手势提示
        }

        Run(long seed, int runs) {
            store.put("runs2", runs);
            game = new Game(store, Sim.mute(), seed, assets);
            game.resize(W, 0, 0);
            w = game.world;
            bot = new Bot(w, seed, 0.3, 0);
        }

        Run start() {
            frames(60, false);
            shotless();
            Sim.tap(game, W * 0.695f, 352);
            return this;
        }

        /** 按钮的热区是绘制时登记的 */
        void shotless() {
            game.render(NONE);
        }

        void frames(int n, boolean play) {
            for (int i = 0; i < n; i++) {
                if (play) bot.step(DT);
                game.update(DT);
            }
        }

        boolean until(BooleanSupplier c, int max) {
            for (int i = 0; i < max && !w.over; i++) {
                bot.step(DT);
                game.update(DT);
                if (c.getAsBoolean()) return true;
            }
            return false;
        }

        void shot(String name) {
            if (!name.contains(only)) return;
            game.render(gfx);
            gfx.end(name);
        }

        /** 清场并跑 n 帧 */
        void clear(int n) {
            for (int i = 0; i < n; i++) {
                w.ents.removeIf(e -> e.x > w.p.x - 200 && e.x < w.p.x + 2600);
                game.update(DT);
            }
        }

        void ride(int kind) {
            w.p.mount = kind;
            w.p.mountT = Player.MOUNT_TIME[kind] * 0.7f;
            w.p.airJumps = 2;
            game.event(World.E_MOUNT, kind);
        }

        Entity add(int type, double dx) {
            double x = w.p.x + dx;
            Entity e = new Entity(type, x, w.ter.y(x));
            e.r = 26;
            e.seed = 0.4f;
            if (type == Entity.PLANE) {
                e.home = 78;
                e.y -= 78;
            }
            if (type == Entity.CRAB) e.hp = 2;
            w.ents.add(e);
            return e;
        }

        void meters(int m) {
            w.startX = w.p.x - m * World.UPM;
        }
    }

    static final Gfx NONE = (Gfx) java.lang.reflect.Proxy.newProxyInstance(Shots.class.getClassLoader(), new Class<?>[]{Gfx.class},
            (o, m, a) -> m.getReturnType() == float.class ? (Object) 40f : null);

    public static void main(String[] args) throws Exception {
        DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(args[0])));
        out.writeInt((int) W);
        assets = Assets.bake(name -> new Tex(name, 1, 1));
        gfx = new RecordGfx(out);
        if (args.length > 1) only = args[1];
        if (only.equals("film")) {
            film(Integer.parseInt(args[2]), Long.parseLong(args[3]));
            out.close();
            return;
        }

        Run a = new Run(7);
        a.frames(260, false);
        a.shot("01-title");
        a.start();
        a.clear(200);
        a.shot("02-run");
        a.w.jump();
        a.clear(24);
        a.shot("03a-jump");
        a.clear(16);
        a.w.jump();
        a.clear(16);
        a.shot("03b-flip");
        a.clear(46);
        a.shot("03c-fall");
        a.clear(100);
        a.w.down();
        a.clear(24);
        a.shot("04-slide");
        a.clear(120);

        Run b = new Run(11).start();
        b.clear(260);
        b.meters(180);
        b.add(Entity.ERASER, 420);
        b.add(Entity.PIN, 560);
        b.add(Entity.PLANE, 690);
        b.add(Entity.CRAB, 800);
        b.add(Entity.SNOWMAN, 930).t = 0.8f;
        b.frames(4, false);
        b.shot("05-foes");
        Run c = new Run(12).start();
        c.clear(260);
        c.add(Entity.SHEET, 330);
        c.add(Entity.STUMP, 560);
        c.add(Entity.ROCK, 700);
        Entity pc = c.add(Entity.PENCIL, 520);
        pc.awake = true;
        pc.home = 74;
        pc.y -= 74;
        Entity pw = c.add(Entity.POWER, 860);
        pw.y -= 120;
        c.frames(3, false);
        c.shot("06-walls");
        for (int k = 0; k < 3; k++) {
            Run s = new Run(13).start();
            s.clear(260);
            s.w.combo = 5 + k * 4;
            s.w.comboT = 4;
            Entity e = s.add(k == 1 ? Entity.PLANE : Entity.ERASER, 190);
            s.w.p.swing = k == 0 ? -1 : k - 1;
            s.w.p.swingT = k == 0 ? 9 : 0.3f;
            s.w.attack();
            s.frames(9 + k * 3, false);
            s.shot("07-slash-" + k);
            s.frames(12, false);
            s.shot("07-slash-" + k + "b");
        }
        String[] names = {"", "yak", "hare", "wok", "kite"};
        for (int k = 1; k <= 4; k++) {
            Run m = new Run(5).start();
            m.clear(240);
            m.meters(500 * k);
            if (k == 4) m.w.p.grounded = false;
            m.ride(k);
            m.clear(120);
            m.shot("08-" + names[k]);
        }
        Run h = new Run(15).start();
        h.clear(260);
        h.add(Entity.ROCK, 60);
        h.frames(20, false);
        h.shot("09-hurt-a");
        h.clear(24);
        h.shot("09-hurt-b");
        h.clear(300);
        h.w.meter = 1;
        for (int k = 0; k < 8; k++) {
            h.clear(k == 0 ? 10 : 22);
            h.shot("10-boost" + k);
        }
        Run n = new Run(31).start();
        n.clear(200);
        n.meters(2000);
        n.w.shield = true;
        n.add(Entity.ERASER, 520);
        n.add(Entity.PLANE, 700);
        n.frames(10, false);
        n.shot("11-night");
        Run d = new Run(33).start();
        d.meters(1350);
        d.w.reset(33);
        d.w.start();
        if (d.until(() -> d.w.ents.stream().anyMatch(e -> e.type == Entity.PLAT && e.x > d.w.p.x + 200 && e.x < d.w.p.x + 340), 120 * 200)) d.shot("12-isles");
        Run f = new Run(21).start();
        if (f.until(() -> f.w.ents.stream().anyMatch(e -> e.type == Entity.CABIN && e.x > f.w.p.x + 220 && e.x < f.w.p.x + 330), 120 * 200)) f.shot("13-cabin");
        if (f.until(() -> f.w.p.line != null, 120 * 200)) {
            f.frames(20, false);
            f.shot("14-rope");
        }
        if (f.until(() -> f.w.ents.stream().anyMatch(e -> e.type == Entity.PENCIL && !e.awake && e.t > 0.3f), 120 * 300)) f.shot("15-pencil");
        Run g = new Run(23).start();
        if (g.until(() -> g.w.ter.gap(g.w.p.x + 240), 120 * 100)) g.shot("16-gap");
        Run t = new Run(41, 0).start();
        if (t.until(() -> t.w.ents.stream().anyMatch(e -> e.type == Entity.ROCK && e.x > t.w.p.x && e.x < t.w.p.x + 380), 120 * 60)) t.shot("17-hint");
        Run p = new Run(17).start();
        p.frames(120 * 9, true);
        p.game.pause();
        p.frames(80, false);
        p.shot("20-pause");
        p.game.back();
        p.w.p.hp = 1;
        p.w.shield = false;
        p.w.boost = 0;
        p.w.p.mount = Player.NONE;
        p.w.p.invuln = 0;
        p.clear(100);
        p.add(Entity.ROCK, 50);
        for (int i = 0; i < 400 && p.w.overT < 0.25f; i++) p.game.update(DT);
        p.shot("21-dying");
        for (int i = 0; i < 1000 && p.game.screen != Game.OVER; i++) p.game.update(DT);
        p.frames(160, false);
        p.shot("22-over");
        Run q = new Run(18);
        q.frames(60, false);
        q.shotless();
        Sim.tap(q.game, W * 0.695f - 123, 476);
        q.frames(90, false);
        q.shot("23-tasks");
        out.close();
    }

    static void film(int seconds, long seed) {
        Run r = new Run(seed);
        r.frames(40, false);
        r.start();
        for (int i = 0; i < seconds * 60 && r.game.screen == Game.PLAY; i++) {
            r.frames(2, true);
            r.game.render(gfx);
            gfx.end(String.format("f%05d", i));
        }
    }
}
