package io.github.capsopasme.snowyhitch.game;

public final class Player {
    public static final int NONE = 0, YAK = 1, HARE = 2, WOK = 3, KITE = 4;
    public static final float[] MOUNT_TIME = {0, 14, 14, 11, 9};
    public static final int HP = 3;

    public double x, y, vx, vy;
    public double speed;            // 贴地时沿坡速度
    public boolean grounded;
    public Entity roof;             // 站在哪座屋顶或浮板上
    public Entity line;             // 正在哪根彩旗索上滑

    public double ang;              // 身体朝向（弧度，顺时针为正）
    public double airTime;
    public double sinceGround;      // 离地多久（土狼时间）

    public int hp;
    public float invuln;
    public float hurtT = 9;         // 上次受伤过去多久
    public float slideT;            // 滑铲剩余时间
    public float flipT = 9;         // 二段跳翻身计时
    public int swing = -1;          // 斩击招式
    public float swingT = 9;
    public int swings;              // 这一轮连到第几下
    public boolean diving;          // 空中下劈
    public int airJumps;
    public float quakeT;            // 牦牛震地冷却
    public double aim;              // 风筝目标高度（离地）

    public int mount;
    public float mountT;
    public double wokSpin;
    public float stride;            // 坐骑步态相位

    void reset() {
        x = 300;
        y = 0;
        vx = vy = speed = 0;
        grounded = true;
        roof = null;
        line = null;
        ang = airTime = sinceGround = wokSpin = 0;
        hp = HP;
        invuln = slideT = mountT = stride = quakeT = 0;
        hurtT = flipT = swingT = 9;
        swing = -1;
        swings = 0;
        diving = false;
        airJumps = 1;
        mount = NONE;
        aim = 220;
    }

    /** 判定框的高度 */
    double tall() {
        if (mount == YAK) return 120;
        if (mount == HARE) return slideT > 0 ? 50 : 104;
        if (mount == WOK) return 100;
        return slideT > 0 ? 36 : 90;
    }

    double half() {
        return mount == YAK ? 48 : mount == WOK ? 42 : mount == HARE ? 34 : 16;
    }

    public boolean sliding() {
        return slideT > 0 && grounded;
    }
}
