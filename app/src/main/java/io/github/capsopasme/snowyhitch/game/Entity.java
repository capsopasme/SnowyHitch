package io.github.capsopasme.snowyhitch.game;

public final class Entity {
    // 地形类：落脚或阻挡
    public static final int ROCK = 0, STUMP = 1, CABIN = 2, FLAGS = 3, PLAT = 4, SHEET = 5;
    // 可拾取
    public static final int MOUNT = 6, POWER = 7;
    // 敌人：橡皮墩、纸飞机、图钉球、铅笔飞矛、剪刀蟹、雪人投手，以及它扔的雪球
    public static final int ERASER = 8, PLANE = 9, PIN = 10, PENCIL = 11, CRAB = 12, SNOWMAN = 13, BALL = 14;

    /** POWER 的种类 */
    public static final int HEART = 0, SHIELD = 1, SOUP = 2;
    /** PLAT 的种类：普通、踩上会塌、上下移动 */
    public static final int SOLID = 0, CRUMBLE = 1, LIFT = 2;

    public int type;
    public int kind;
    public double x, y;     // 底部中心；CABIN、FLAGS、PLAT 为左端
    public double x2, y2;   // 右端
    public double home;     // PLAT 的基准高度 / PENCIL 离地高度
    public double vx, vy;
    public float r;         // 碰撞半径或高度
    public float seed;
    public float t;         // 行为计时
    public float flash;     // 受击闪白
    public int hp = 1;
    public boolean awake;   // 主角靠近后才开始行动
    public boolean dead;
    public boolean passed;  // 已经结算过闪避 / 踩过
    public boolean mine;    // 被打回去的雪球

    public Entity(int type, double x, double y) {
        this.type = type;
        this.x = x;
        this.y = y;
        this.x2 = x;
        this.y2 = y;
    }

    public boolean foe() {
        return type >= ERASER;
    }

    /** 落脚的长条（屋顶、滑索、浮板） */
    public boolean wide() {
        return type == CABIN || type == FLAGS || type == PLAT;
    }

    /** 最右端，用于回收 */
    public double right() {
        return wide() ? x2 : x + 60;
    }

    public static final double CABIN_EAVE = 82;

    /** 小木屋屋顶离地高度 */
    public double roofHeight(double px) {
        double k = (px - x) / (x2 - x);
        if (k < 0) k = 0;
        if (k > 1) k = 1;
        return CABIN_EAVE + (r - CABIN_EAVE) * (1 - Math.abs(2 * k - 1));
    }

    /** 彩旗索在 px 处的 y（略微下垂） */
    public double lineY(double px) {
        double k = (px - x) / (x2 - x);
        if (k < 0) k = 0;
        if (k > 1) k = 1;
        return y + (y2 - y) * k + 26 * 4 * k * (1 - k);
    }

    // 判定框：半宽、下沿离 y 的距离、上沿离 y 的距离（都朝上为正）
    double half() {
        switch (type) {
            case ROCK:
            case STUMP:
                return r * 0.72;
            case ERASER:
                return 22;
            case PLANE:
                return 30;
            case PIN:
                return 18;
            case PENCIL:
                return 50;
            case CRAB:
                return 28;
            case SNOWMAN:
                return 22;
            case BALL:
                return 9;
            case SHEET:
                return 26;
            default:
                return 20;
        }
    }

    double low() {
        switch (type) {
            case PLANE:
                return -11;
            case PENCIL:
                return -7;
            case BALL:
                return -9;
            case SHEET:
                return 58;
            default:
                return 0;
        }
    }

    double high() {
        switch (type) {
            case ROCK:
            case STUMP:
                return r * 0.96;
            case ERASER:
                return 50;
            case PLANE:
                return 12;
            case PIN:
                return 42;
            case PENCIL:
                return 8;
            case CRAB:
                return 74;
            case SNOWMAN:
                return 82;
            case BALL:
                return 9;
            case SHEET:
                return 224;
            default:
                return 40;
        }
    }
}
