import io.github.capsopasme.snowyhitch.game.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.*;
import javax.imageio.ImageIO;

/** 用机器人跑游戏，在若干时刻把画面存成 PNG。用法：java Shots 输出目录 */
public class Shots {
    static final float W = 1600, H = 720;
    static String out;

    static final class Silent implements Game.Platform {
        public void sfx(int id, float v, float r) {}

        public void haptic(int s) {}

        public void loops(float a, float b) {}

        public void music(int l) {}
    }

    static final class Run {
        final Sim.Mem store = new Sim.Mem();
        final Game game;
        final Bot bot;
        final BufferedImage img = new BufferedImage(1600, 720, BufferedImage.TYPE_INT_RGB);
        final AwtGfx gfx = new AwtGfx(img);

        Run(long seed) {
            game = new Game(store, new Silent(), seed);
            game.resize(W, 0, 0);
            bot = new Bot(game.world, seed, 0.28, 0.8f);
        }

        void start() {
            frames(30, false);
            game.down(800, 500);
            game.up();
        }

        void frames(int n, boolean play) {
            for (int i = 0; i < n; i++) {
                if (play) bot.step();
                game.update(1f / 120);
                if (i % 12 == 0) game.render(gfx);
            }
        }

        /** 一直玩到条件成立 */
        boolean until(java.util.function.BooleanSupplier c, int max) {
            for (int i = 0; i < max; i++) {
                bot.step();
                game.update(1f / 120);
                if (c.getAsBoolean()) return true;
                if (game.world.over) return false;
            }
            return false;
        }

        void shot(String name) throws Exception {
            game.render(gfx);
            ImageIO.write(img, "png", new File(out, name + ".png"));
        }
    }

    static void ride(Run r, int kind) {
        World w = r.game.world;
        w.p.mount = kind;
        w.p.mountT = Player.MOUNT_TIME[kind];
        w.p.airJumps = 2;
    }

    public static void main(String[] args) throws Exception {
        out = args[0];
        new File(out).mkdirs();
        Run a = new Run(7);
        a.frames(150, false);
        a.shot("01-title");
        a.start();
        a.frames(120 * 4, true);
        a.shot("02-start");
        Player p = a.game.world.p;
        a.until(() -> !p.grounded && p.airTime > 0.45 && Math.abs(p.spun) > 2, 120 * 60);
        a.shot("03-flip");
        a.until(() -> a.game.world.ents.stream().anyMatch(e -> e.type == Entity.CABIN && !e.dead && e.x - p.x < 500 && e.x > p.x + 150), 120 * 90);
        a.shot("04-cabin");
        a.until(() -> a.game.world.ents.stream().anyMatch(e -> e.type == Entity.MOUNT && !e.dead && e.x - p.x < 520 && e.x > p.x + 250), 120 * 90);
        a.shot("05-wildmount");
        a.until(() -> a.game.world.ents.stream().anyMatch(e -> e.type == Entity.FLAGS && e.x - p.x < 100 && e.x2 > p.x + 600), 120 * 120);
        a.frames(40, true);
        a.shot("06-flags");

        int[] kinds = {Player.YAK, Player.HARE, Player.WOK, Player.KITE};
        String[] names = {"yak", "hare", "wok", "kite"};
        for (int i = 0; i < 4; i++) {
            Run m = new Run(20 + i);
            m.start();
            m.frames(120 * 6, true);
            m.game.world.startX = m.game.world.p.x - 40.0 * 700 * i;
            ride(m, kinds[i]);
            m.frames(120 * 2 + 30, true);
            m.shot("1" + i + "-" + names[i]);
        }
        Run b = new Run(99);
        b.start();
        b.frames(120 * 8, true);
        b.game.world.startX = b.game.world.p.x - 40.0 * 2200;
        b.game.world.meter = 1;
        b.frames(150, true);
        b.shot("20-boost-night");
        b.until(() -> b.game.world.p.x - b.game.world.ax < 430, 120);
        b.game.world.boost = 0;
        b.game.world.ax = b.game.world.p.x - 330;
        b.frames(30, true);
        b.shot("21-avalanche");
        b.game.pause();
        b.frames(80, false);
        b.shot("22-pause");
        b.game.back();
        b.game.world.ax = b.game.world.p.x - 40;
        b.game.world.shield = false;
        b.game.world.p.mount = 0;
        b.frames(60, false);
        b.shot("23-swallow");
        b.frames(400, false);
        b.shot("24-over");
        Run c = new Run(3);
        c.start();
        c.until(() -> c.game.world.ter.gap(c.game.world.p.x + 250), 120 * 300);
        c.shot("30-crevasse");
    }
}
