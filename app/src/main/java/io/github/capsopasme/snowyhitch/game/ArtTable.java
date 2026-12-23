package io.github.capsopasme.snowyhitch.game;

/** 由 tools/art/make_art.py 生成，不要手改。每项是贴图相对锚点的 左、上、宽、高（设计单位）。 */
final class ArtTable {
    private ArtTable() {}

    static final String[] NAMES = {
            "amulet", "bell", "bowl", "cabin", "door", "fleck", "h_apex", "h_apex_g",
            "h_crawl", "h_crawl_g", "h_down", "h_down_g", "h_fall", "h_fall_g", "h_glide", "h_glide_g",
            "h_idle", "h_idle_g", "h_jump", "h_jump_g", "h_land", "h_land_g", "h_leap", "h_leap_g",
            "h_rise", "h_rise_g", "h_title", "h_title_g", "h_tuck", "h_tuck_g", "hareBody", "hareEar",
            "hareFore", "hareHead", "hareHind", "hareTail", "kite", "lantern", "magnet", "pine0",
            "pine1", "pine2", "pine3", "puff", "ring", "rock0", "rock1", "rock2",
            "snowman0", "snowman1", "snowman2", "splat0", "splat1", "splat2", "splat3", "star0",
            "star1", "stump", "tassel", "window", "wokBack", "wokFront", "yakBody", "yakHead",
            "yakLeg", "yakTail",
    };

    static final float[] BOX = {
            -18.00f, -22.00f, 36.00f, 50.00f, // amulet
            -16.00f, -20.00f, 32.00f, 38.00f, // bell
            -22.00f, -16.00f, 44.00f, 36.00f, // bowl
            -32.00f, -168.00f, 364.29f, 214.29f, // cabin
            172.00f, -66.00f, 68.24f, 86.18f, // door
            -10.00f, -10.00f, 20.00f, 20.00f, // fleck
            -72.50f, -100.52f, 104.98f, 103.53f, // h_apex
            -82.94f, -110.96f, 125.28f, 124.12f, // h_apex_g
            -69.60f, -74.72f, 107.30f, 79.17f, // h_crawl
            -80.04f, -85.16f, 127.60f, 99.76f, // h_crawl_g
            -75.98f, -74.72f, 118.03f, 79.75f, // h_down
            -86.42f, -85.16f, 139.20f, 100.92f, // h_down_g
            -74.24f, -98.78f, 110.20f, 90.19f, // h_fall
            -84.68f, -109.22f, 131.08f, 111.36f, // h_fall_g
            -71.92f, -97.04f, 113.39f, 87.87f, // h_glide
            -82.36f, -107.48f, 134.56f, 109.04f, // h_glide_g
            -75.98f, -105.45f, 107.30f, 109.62f, // h_idle
            -86.42f, -115.89f, 127.60f, 129.92f, // h_idle_g
            -68.44f, -98.20f, 100.92f, 105.27f, // h_jump
            -78.88f, -108.64f, 121.80f, 126.44f, // h_jump_g
            -73.08f, -83.42f, 119.19f, 89.61f, // h_land
            -83.52f, -93.86f, 140.36f, 110.20f, // h_land_g
            -72.50f, -104.00f, 109.91f, 102.37f, // h_leap
            -82.94f, -114.44f, 131.08f, 122.96f, // h_leap_g
            -67.28f, -90.38f, 106.43f, 95.70f, // h_rise
            -77.72f, -100.82f, 127.60f, 116.00f, // h_rise_g
            -139.50f, -152.00f, 187.50f, 150.75f, // h_title
            -144.90f, -157.40f, 198.00f, 161.40f, // h_title_g
            -62.06f, -108.64f, 102.95f, 111.36f, // h_tuck
            -72.50f, -119.08f, 124.12f, 132.24f, // h_tuck_g
            -48.00f, -64.00f, 84.12f, 72.06f, // hareBody
            -11.00f, -46.00f, 22.06f, 52.06f, // hareEar
            -9.00f, -8.00f, 26.18f, 32.06f, // hareFore
            -18.00f, -30.00f, 60.00f, 52.06f, // hareHead
            -18.00f, -10.00f, 44.12f, 36.18f, // hareHind
            -16.00f, -16.00f, 32.06f, 32.06f, // hareTail
            -98.00f, -46.00f, 196.00f, 102.00f, // kite
            20.00f, -70.00f, 36.18f, 58.24f, // lantern
            -18.00f, -20.00f, 36.00f, 40.00f, // magnet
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
