package io.github.capsopasme.snowyhitch.game;

public final class Entity {
    public static final int ROCK = 0, STUMP = 1, SNOWMAN = 2, CABIN = 3, FLAGS = 4,
            BELL = 5, MOUNT = 6, POWER = 7;
    public static final int MAGNET = 0, SHIELD = 1, SOUP = 2;

    public int type;
    public int kind;        // MOUNT 的坐骑种类 / POWER 的道具种类
    public double x, y;     // 物体底部中心；CABIN、FLAGS 为左端
    public double x2, y2;   // FLAGS 右端；CABIN 右端 x2
    public float r;         // 碰撞半径或高度
    public float seed;
    public boolean dead;    // 已被拾取或撞碎
    public boolean passed;  // 已结算过“擦身而过”

    public Entity(int type, double x, double y) {
        this.type = type;
        this.x = x;
        this.y = y;
        this.x2 = x;
        this.y2 = y;
    }

    /** 最右端，用于回收 */
    public double right() {
        return type == CABIN || type == FLAGS ? x2 : x + 60;
    }

    /** 小木屋屋顶离地高度 */
    public double roofHeight(double px) {
        double t = (px - x) / (x2 - x);
        if (t < 0) t = 0;
        if (t > 1) t = 1;
        return CABIN_EAVE + (r - CABIN_EAVE) * (1 - Math.abs(2 * t - 1));
    }

    public static final double CABIN_EAVE = 82;

    /** 彩旗索在 px 处的 y（略微下垂） */
    public double lineY(double px) {
        double t = (px - x) / (x2 - x);
        if (t < 0) t = 0;
        if (t > 1) t = 1;
        return y + (y2 - y) * t + 26 * 4 * t * (1 - t);
    }
}
