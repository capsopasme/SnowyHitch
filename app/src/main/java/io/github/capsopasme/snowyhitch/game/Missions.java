package io.github.capsopasme.snowyhitch.game;

/**
 * 同时进行 3 个任务；每完成 3 个升一级，得分倍率 +1，并解锁新的围巾颜色。
 * 任务按顺序发放，做完一轮后目标值加码。
 */
public final class Missions {
    public static final int DIST = 0, BELLS = 1, FLIPS = 2, CHAIN = 3, PERFECT = 4, SNOWMEN = 5, SMASH = 6,
            GRIND = 7, BOOSTS = 8, RIDE_YAK = 9, RIDE_HARE = 10, RIDE_WOK = 11, RIDE_KITE = 12,
            KINDS = 13, CREVASSE = 14, ROOF = 15, STOMP = 16, TOTAL_BELLS = 17, TYPES = 18;

    private static final String[] TEXT = {
            "单局滑行 %d 米", "单局收集 %d 个铃铛", "单局完成 %d 次后空翻", "一次腾空连翻 %d 圈",
            "单局完美落地 %d 次", "单局撞散 %d 个雪人", "单局撞碎 %d 个障碍", "单局在彩旗索上滑 %d 秒",
            "单局发动 %d 次顺风冲刺", "单局骑大牦牛 %d 米", "单局骑雪团兔 %d 米", "单局坐老铁锅 %d 米",
            "单局乘风筝飞 %d 米", "单局搭上 %d 种顺风车", "单局飞越 %d 道冰裂缝", "单局踏上屋顶 %d 次",
            "单局用牦牛震地 %d 次", "累计收集 %d 个铃铛"
    };

    private static final int[][] LIST = {
            {DIST, 300}, {BELLS, 30}, {FLIPS, 2}, {RIDE_YAK, 100}, {SNOWMEN, 3}, {PERFECT, 3},
            {DIST, 700}, {CHAIN, 2}, {SMASH, 4}, {ROOF, 1}, {BOOSTS, 1}, {RIDE_HARE, 150},
            {BELLS, 80}, {GRIND, 2}, {CREVASSE, 1}, {KINDS, 2}, {STOMP, 2}, {RIDE_WOK, 150},
            {FLIPS, 8}, {TOTAL_BELLS, 600}, {RIDE_KITE, 120}, {DIST, 1500}, {PERFECT, 10}, {SNOWMEN, 12},
            {CHAIN, 3}, {BOOSTS, 3}, {KINDS, 3}, {GRIND, 6}, {SMASH, 15}, {DIST, 2500},
            {ROOF, 4}, {CREVASSE, 3}, {BELLS, 180}, {FLIPS, 15}, {KINDS, 4}, {DIST, 3500}
    };

    private final Store store;
    public final int[] id = new int[3];
    public final int[] progress = new int[3];
    public final boolean[] done = new boolean[3]; // 本局刚完成，结算时换新
    public int next, completed;

    public Missions(Store store) {
        this.store = store;
        completed = store.get("m_done", 0);
        next = store.get("m_next", 0);
        for (int i = 0; i < 3; i++) {
            id[i] = store.get("m_id" + i, -1);
            progress[i] = store.get("m_pr" + i, 0);
            if (id[i] < 0) id[i] = next++;
        }
        save();
    }

    public int level() {
        return completed / 3;
    }

    public int multiplier() {
        return 1 + Math.min(19, level());
    }

    private static int type(int n) {
        return LIST[n % LIST.length][0];
    }

    public int type(int slot, boolean unused) {
        return type(id[slot]);
    }

    public int target(int slot) {
        int n = id[slot], cycle = n / LIST.length;
        int base = LIST[n % LIST.length][1], t = type(n);
        if (cycle == 0 || t == KINDS || t == CHAIN) return base;
        return (int) (base * (1 + 0.5 * cycle));
    }

    public String text(int slot) {
        return String.format(TEXT[type(id[slot])], target(slot));
    }

    /** 开局时把单局型任务清零 */
    public void startRun() {
        for (int i = 0; i < 3; i++) {
            if (type(id[i]) != TOTAL_BELLS) progress[i] = 0;
            done[i] = false;
        }
    }

    /**
     * 上报进度。cumulative=true 表示累加，否则取本局最大值。
     *
     * @return 刚刚完成的任务槽位，没有则 -1
     */
    int report(int t, int value, boolean add) {
        int finished = -1;
        for (int i = 0; i < 3; i++) {
            if (done[i] || type(id[i]) != t) continue;
            progress[i] = add ? progress[i] + value : Math.max(progress[i], value);
            if (progress[i] >= target(i)) {
                progress[i] = target(i);
                done[i] = true;
                completed++;
                finished = i;
                save();
            }
        }
        return finished;
    }

    /** 一局结束：换掉已完成的任务 */
    public void endRun() {
        for (int i = 0; i < 3; i++) {
            if (done[i]) {
                id[i] = next++;
                progress[i] = 0;
                done[i] = false;
            } else if (type(id[i]) != TOTAL_BELLS) {
                progress[i] = 0;
            }
        }
        save();
    }

    public void save() {
        // 已完成但还没换新的任务：存档里直接换掉，免得中途退出后重复计数
        store.put("m_done", completed);
        int n = next;
        for (int i = 0; i < 3; i++) {
            if (done[i]) {
                store.put("m_id" + i, n++);
                store.put("m_pr" + i, 0);
            } else {
                store.put("m_id" + i, id[i]);
                store.put("m_pr" + i, progress[i]);
            }
        }
        store.put("m_next", n);
    }
}
