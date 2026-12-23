package io.github.capsopasme.snowyhitch.game;

public final class Player {
    public static final int NONE = 0, YAK = 1, HARE = 2, WOK = 3, KITE = 4;
    public static final String[] MOUNT_NAMES = {"", "大牦牛", "雪团兔", "老铁锅", "沙燕风筝"};
    public static final String[] MOUNT_HINTS = {"", "按住震地", "空中还能点两下", "按住打旋", "按住上升"};
    public static final float[] MOUNT_TIME = {0, 16, 15, 11, 8.5f};

    public double x, y, vx, vy;
    public double speed;            // 贴地时沿坡速度
    public boolean grounded;
    public Entity roof;             // 站在哪座小木屋顶上
    public Entity line;             // 正在哪根彩旗索上滑

    public double ang;              // 身体朝向（弧度，顺时针为正）
    public double angVel;
    public double spun;             // 本次腾空累计转过的角度
    public double wokSpin;          // 铁锅平转角度
    public double airTime;
    public double sinceGround;      // 离地多久（土狼时间）

    public float tumble;            // 摔倒剩余时间
    public float invuln;
    public float slowT;             // 摔倒后减速的缓冲时间
    public double slowTo;
    public int mount;
    public float mountT;
    public int airJumps;
    public boolean stomping;
    public boolean softLanding;     // 下一次落地不判摔（风筝结束、被救起）
    public float squash;            // 落地压缩动画
    public float stride;            // 坐骑步态相位

    void reset() {
        x = 300;
        y = 0;
        vx = vy = speed = 0;
        grounded = true;
        roof = null;
        line = null;
        ang = angVel = spun = wokSpin = airTime = sinceGround = 0;
        tumble = invuln = mountT = squash = stride = slowT = 0;
        slowTo = 0;
        mount = NONE;
        airJumps = 0;
        stomping = false;
        softLanding = false;
    }
}
