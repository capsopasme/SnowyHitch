import io.github.capsopasme.snowyhitch.game.*;

/** 自动试玩：看见障碍就跳，滞空够长就翻。用来查错和调难度。 */
final class Bot {
    private final World w;
    private final Rng rng;
    private final double react;   // 提前多少秒起跳
    private final float flipWish; // 想翻跟头的概率
    private boolean wantFlip, held;
    private double pressT;

    Bot(World w, long seed, double react, float flipWish) {
        this.w = w;
        this.rng = new Rng(seed);
        this.react = react;
        this.flipWish = flipWish;
    }

    private void press() {
        if (!held) {
            w.press();
            held = true;
            pressT = w.time;
        }
    }

    private void release() {
        if (held) {
            w.release();
            held = false;
        }
    }

    private double airLeft() {
        Player p = w.p;
        double x = p.x, y = p.y, vy = p.vy;
        for (int i = 1; i < 240; i++) {
            vy += World.G / 60;
            x += p.vx / 60;
            y += vy / 60;
            if (!w.ter.gap(x) && y >= w.ter.y(x)) return i / 60.0;
        }
        return 4;
    }

    private boolean danger() {
        Player p = w.p;
        double v = Math.max(300, p.speed);
        double near = p.x + v * 0.04, far = p.x + v * react;
        for (double x = near; x <= far + 40; x += 20) if (w.ter.gap(x)) return true;
        boolean smasher = w.boost > 0 || p.mount == Player.YAK || p.mount == Player.WOK;
        for (Entity e : w.ents) {
            if (e.dead || smasher) continue;
            if ((e.type == Entity.ROCK || e.type == Entity.STUMP) && e.x > near && e.x < far) return true;
            if (e.type == Entity.CABIN && e.x > near && e.x < far + v * 0.08) return true;
        }
        return false;
    }

    void step() {
        Player p = w.p;
        if (w.over) {
            release();
            return;
        }
        if (p.mount == Player.KITE) {
            if (p.y > w.ter.y(p.x) - 260) press();
            else if (p.y < w.ter.y(p.x) - 340) release();
            return;
        }
        if (p.grounded || p.line != null) {
            if (held && w.time - pressT > 0.05) release();
            if (!held && (danger() || (p.line == null && rng.chance(0.004f)))) {
                press();
                wantFlip = rng.chance(flipWish);
            }
            return;
        }
        double left = airLeft();
        if (p.mount == Player.YAK) {
            if (held && w.time - pressT > 0.05 && !wantFlip) release();
            return;
        }
        if (p.mount == Player.HARE && p.airJumps > 0 && p.vy > 200 && danger() && !held) {
            press();
            wantFlip = false;
            return;
        }
        double turn = Math.PI * 2;
        double done = Math.abs(p.spun) % turn;
        double need = (turn - done) / 9.3;
        if (held) {
            if (!wantFlip) {
                if (w.time - pressT > 0.05) release();
                return;
            }
            boolean nearFull = done > turn - 0.45 || (done < 0.3 && Math.abs(p.spun) > 3);
            if (nearFull && left < turn / 9.3 + 0.18) release();
            else if (!nearFull && left < need * 0.8) release();
        } else if (wantFlip && left > turn / 9.3 + 0.17 && p.tumble <= 0 && done < 0.5) {
            press();
        }
    }
}
