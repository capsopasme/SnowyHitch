package io.github.capsopasme.snowyhitch.game;

/**
 * 同时进行 3 个任务；每完成 3 个升一级，得分倍率 +1，并解锁新的魂火颜色。
 * 任务按顺序发放，做完一轮后目标值加码。界面上主要用图标表示，文字只在任务页出现。
 */
public final class Missions {
    public static final int DIST = 0, KILLS = 1, COMBO = 2, SLIDE = 3, STOMP = 4, REFLECT = 5, GRIND = 6, BOOST = 7,
            GAP = 8, ROOF = 9, RIDE = 10, KINDS = 14, TOTAL = 15;

    private static final String[] TEXT = {
            "跑 %d 米", "击败 %d 个敌人", "连击 %d", "滑铲躲过 %d 次", "踩扁 %d 个敌人", "打回 %d 个雪球",
            "滑索 %d 秒", "无敌冲刺 %d 次", "跳过 %d 道裂缝", "跑上 %d 座屋顶", "骑牦牛 %d 米", "骑雪兔 %d 米",
            "坐铁锅 %d 米", "乘风筝 %d 米", "骑 %d 种坐骑", "累计击败 %d 个"
    };

    private static final int[][] LIST = {
            {DIST, 300}, {KILLS, 10}, {SLIDE, 3}, {STOMP, 2}, {COMBO, 6}, {RIDE, 100},
            {DIST, 700}, {KILLS, 25}, {GAP, 2}, {BOOST, 1}, {REFLECT, 1}, {RIDE + 1, 150},
            {SLIDE, 10}, {GRIND, 2}, {COMBO, 12}, {KINDS, 2}, {ROOF, 2}, {RIDE + 2, 150},
            {KILLS, 50}, {STOMP, 8}, {RIDE + 3, 150}, {DIST, 1500}, {TOTAL, 300}, {REFLECT, 4},
            {BOOST, 3}, {COMBO, 25}, {KINDS, 3}, {GAP, 8}, {SLIDE, 20}, {DIST, 2500},
            {KILLS, 90}, {GRIND, 6}, {STOMP, 15}, {ROOF, 6}, {KINDS, 4}, {DIST, 3500}
    };

    private final Store store;
    public final int[] id = new int[3];
    public final int[] progress = new int[3];
    public final boolean[] done = new boolean[3]; // 本局刚完成，结算时换新
    public int next, completed;

    public Missions(Store store) {
        this.store = store;
        completed = store.get("m_done", 0); // 等级沿用旧版存档，任务本身换成新的一套
        next = store.get("q_next", 0);
        for (int i = 0; i < 3; i++) {
            id[i] = store.get("q_id" + i, -1);
            progress[i] = store.get("q_pr" + i, 0);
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

    private static int typeOf(int n) {
        return LIST[n % LIST.length][0];
    }

    public int type(int slot) {
        return typeOf(id[slot]);
    }

    public int target(int slot) {
        int n = id[slot], cycle = n / LIST.length;
        int base = LIST[n % LIST.length][1], t = typeOf(n);
        if (cycle == 0 || t == KINDS) return base;
        return (int) (base * (1 + 0.5 * cycle));
    }

    public String text(int slot) {
        return String.format(TEXT[type(slot)], target(slot));
    }

    /** 开局时把单局型任务清零 */
    public void startRun() {
        for (int i = 0; i < 3; i++) {
            if (type(i) != TOTAL) progress[i] = 0;
            done[i] = false;
        }
    }

    /**
     * 上报进度。add=true 表示累加，否则取本局最大值。
     *
     * @return 刚刚完成的任务槽位，没有则 -1
     */
    int report(int t, int value, boolean add) {
        int finished = -1;
        for (int i = 0; i < 3; i++) {
            if (done[i] || type(i) != t) continue;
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
            } else if (type(i) != TOTAL) {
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
                store.put("q_id" + i, n++);
                store.put("q_pr" + i, 0);
            } else {
                store.put("q_id" + i, id[i]);
                store.put("q_pr" + i, progress[i]);
            }
        }
        store.put("q_next", n);
    }
}
