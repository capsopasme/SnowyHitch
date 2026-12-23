import io.github.capsopasme.snowyhitch.game.*;

/** 自动试玩：看前方是什么就做对应的动作。用来查错和调难度。 */
final class Bot {
    private final World w;
    private final Rng rng;
    private final double react;  // 提前多少秒动手
    private final double slip;   // 每个威胁失手的概率
    private Entity last;
    private boolean ignore;
    private double cool;

    Bot(World w, long seed, double react, double slip) {
        this.w = w;
        this.rng = new Rng(seed);
        this.react = react;
        this.slip = slip;
    }

    /** 每个新威胁掷一次骰子，决定这次会不会反应不过来 */
    private boolean miss(Entity e) {
        if (e != last) {
            last = e;
            ignore = rng.f() < slip;
        }
        return ignore;
    }

    void step(float dt) {
        Player p = w.p;
        cool -= dt;
        if (w.over || !w.running || cool > 0) return;
        double v = Math.max(300, p.speed);
        if (p.mount == Player.KITE) {
            for (Entity e : w.ents) {
                if (e.type == Entity.PLANE && !e.dead && e.x > p.x && e.x < p.x + 700) {
                    double want = w.ter.y(e.x) - e.y + 40;
                    w.steer((p.aim - want) * 0.2);
                    if (e.x < p.x + 130) act(3);
                    break;
                }
            }
            return;
        }
        // 半空中：快掉进缝里就二段跳
        if (!p.grounded && p.line == null) {
            if (p.vy > 120 && p.airJumps > 0) {
                double x = p.x, y = p.y, vy = p.vy;
                boolean safe = false;
                for (int i = 0; i < 80; i++) {
                    vy += World.G / 60;
                    double py = y;
                    x += p.vx / 60;
                    y += vy / 60;
                    if (!w.ter.gap(x) && y >= w.ter.y(x)) {
                        safe = y - w.ter.y(x) < 60;
                        break;
                    }
                    for (Entity e : w.ents) {
                        if (e.type == Entity.PLAT && !e.dead && x > e.x && x < e.x2 - 20 && py <= e.y + 6 && y >= e.y) safe = true;
                    }
                    if (safe) break;
                }
                if (!safe && rng.f() > slip * 0.4) {
                    act(1);
                    return;
                }
            }
        }
        boolean smasher = w.boost > 0 || p.mount == Player.YAK || p.mount == Player.WOK;
        if (p.grounded) { // 缺口：离边沿不远时起跳
            double near = v * 0.07 + 26;
            boolean onPlat = p.roof != null && p.roof.type == Entity.PLAT;
            boolean edge = onPlat ? p.x + near > p.roof.x2 : w.ter.gap(p.x + near);
            if (edge && !(p.line != null)) {
                act(1);
                return;
            }
        }
        if (smasher) return;
        Entity next = null;
        for (Entity e : w.ents) {
            if (e.dead || e.passed || e.type == Entity.FLAGS || e.type == Entity.PLAT || e.type == Entity.MOUNT
                    || e.type == Entity.POWER || e.mine || e.type == Entity.PENCIL && !e.awake) continue;
            if (e.x < p.x + 10) continue;
            if (next == null || e.x < next.x) next = e;
        }
        if (next == null) return;
        double closing = v + (next.type == Entity.PENCIL ? 640 : next.type == Entity.PLANE ? 190 : next.type == Entity.PIN ? 165
                : next.type == Entity.BALL ? 330 : next.type == Entity.ERASER ? 60 : 0);
        double eta = (next.x - p.x) / closing;
        if (eta > react + 0.05 || miss(next)) return;
        switch (next.type) {
            case Entity.ROCK:
            case Entity.STUMP:
            case Entity.CABIN:
                if (p.grounded && eta < react) act(1);
                break;
            case Entity.SHEET:
                if (p.grounded && eta < 0.22) act(2);
                break;
            case Entity.PENCIL:
                if (!p.grounded) break;
                if (next.home < 40 ? eta < 0.24 : eta < 0.3) act(next.home < 40 ? 1 : 2);
                break;
            default:
                if (next.x - p.x < 150 + closing * 0.05) act(3);
                break;
        }
    }

    private void act(int k) {
        if (k == 1) w.jump();
        else if (k == 2) w.down();
        else w.attack();
        cool = k == 3 ? 0.2 : 0.12;
    }
}
