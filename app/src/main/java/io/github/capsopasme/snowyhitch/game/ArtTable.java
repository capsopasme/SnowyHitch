package io.github.capsopasme.snowyhitch.game;

/** 由 tools/art/make_art.py 生成，不要手改。每项是贴图相对锚点的 左、上、宽、高（设计单位）。 */
final class ArtTable {
    private ArtTable() {}

    static final String[] NAMES = {
            "cabin", "door", "fleck", "hareBody", "hareEar", "hareFore", "hareHead", "hareHind",
            "hareTail", "hp_arm", "hp_arm_e", "hp_cape", "hp_cape_e", "hp_collar", "hp_collar_e", "hp_foot",
            "hp_foot_e", "hp_helm", "hp_helm_e", "hp_robe", "hp_robe_e", "hp_shin", "hp_shin_e", "hp_thigh",
            "hp_thigh_e", "hp_torso", "hp_torso_e", "kite", "lantern", "pine0", "pine1", "pine2",
            "pine3", "puff", "ring", "rock0", "rock1", "rock2", "snowman0", "snowman1",
            "snowman2", "splat0", "splat1", "splat2", "splat3", "star0", "star1", "stump",
            "tassel", "window", "wokBack", "wokFront", "yakBody", "yakHead", "yakLeg", "yakTail",
    };

    static final float[] BOX = {
            -32.00f, -168.00f, 364.29f, 214.29f, // cabin
            172.00f, -66.00f, 68.24f, 86.18f, // door
            -10.00f, -10.00f, 20.00f, 20.00f, // fleck
            -48.00f, -64.00f, 84.12f, 72.06f, // hareBody
            -11.00f, -46.00f, 22.06f, 52.06f, // hareEar
            -9.00f, -8.00f, 26.18f, 32.06f, // hareFore
            -18.00f, -30.00f, 60.00f, 52.06f, // hareHead
            -18.00f, -10.00f, 44.12f, 36.18f, // hareHind
            -16.00f, -16.00f, 32.06f, 32.06f, // hareTail
            -5.60f, -7.35f, 25.90f, 45.85f, // hp_arm
            -5.60f, -7.35f, 25.90f, 45.85f, // hp_arm_e
            -117.75f, -5.25f, 123.75f, 81.75f, // hp_cape
            -117.75f, -5.25f, 123.75f, 81.75f, // hp_cape_e
            -31.02f, -33.00f, 42.90f, 40.59f, // hp_collar
            -31.02f, -33.00f, 42.90f, 40.59f, // hp_collar_e
            -9.00f, -6.00f, 24.00f, 15.00f, // hp_foot
            -9.00f, -6.00f, 24.00f, 15.00f, // hp_foot_e
            -23.76f, -31.35f, 37.95f, 34.65f, // hp_helm
            -23.76f, -31.35f, 37.95f, 34.65f, // hp_helm_e
            -52.00f, -4.00f, 60.25f, 49.75f, // hp_robe
            -52.00f, -4.00f, 60.25f, 49.75f, // hp_robe_e
            -18.00f, -11.00f, 30.00f, 41.00f, // hp_shin
            -18.00f, -11.00f, 30.00f, 41.00f, // hp_shin_e
            -12.00f, -11.00f, 24.00f, 42.00f, // hp_thigh
            -12.00f, -11.00f, 24.00f, 42.00f, // hp_thigh_e
            -10.80f, -34.80f, 32.70f, 39.00f, // hp_torso
            -10.80f, -34.80f, 32.70f, 39.00f, // hp_torso_e
            -98.00f, -46.00f, 196.00f, 102.00f, // kite
            20.00f, -70.00f, 36.18f, 58.24f, // lantern
            -100.00f, -170.00f, 200.00f, 186.15f, // pine0
            -100.00f, -208.00f, 200.00f, 224.23f, // pine1
            -100.00f, -146.00f, 200.00f, 162.31f, // pine2
            -100.00f, -234.00f, 200.00f, 250.00f, // pine3
            -32.00f, -28.00f, 64.00f, 54.00f, // puff
            -72.00f, -72.00f, 144.17f, 144.17f, // ring
            -46.00f, -50.00f, 94.12f, 64.12f, // rock0
            -46.00f, -50.00f, 94.12f, 64.12f, // rock1
            -46.00f, -50.00f, 94.12f, 64.12f, // rock2
            -44.00f, -96.00f, 88.00f, 104.00f, // snowman0
            -44.00f, -96.00f, 88.00f, 104.00f, // snowman1
            -44.00f, -96.00f, 88.00f, 104.00f, // snowman2
            -66.00f, -66.00f, 132.00f, 132.00f, // splat0
            -66.00f, -66.00f, 132.00f, 132.00f, // splat1
            -66.00f, -66.00f, 132.00f, 132.00f, // splat2
            -66.00f, -66.00f, 132.00f, 132.00f, // splat3
            -42.00f, -42.00f, 84.00f, 84.00f, // star0
            -42.00f, -42.00f, 84.00f, 84.00f, // star1
            -36.00f, -48.00f, 78.24f, 62.06f, // stump
            -9.00f, -5.00f, 18.24f, 35.00f, // tassel
            40.00f, -54.00f, 96.18f, 62.06f, // window
            -60.00f, -44.00f, 120.00f, 32.06f, // wokBack
            -66.00f, -40.00f, 132.06f, 50.00f, // wokFront
            -68.00f, -98.00f, 130.00f, 112.06f, // yakBody
            -12.00f, -48.00f, 60.00f, 80.00f, // yakHead
            -11.00f, -7.00f, 23.24f, 37.06f, // yakLeg
            -34.00f, -12.00f, 42.06f, 50.00f, // yakTail
    };
}
