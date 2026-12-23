package io.github.capsopasme.snowyhitch.game;

/**
 * AGSL 着色器。每个像素只查几次噪声贴图，不在片元里现算噪声，省电也不掉帧。
 * 参数统一放在 u[] 里；noise 是 256×256 的可平铺噪声（r 大块、g 中等、b 细颗粒），
 * field 是每帧改写的数据贴图。
 */
public final class Shaders {
    private Shaders() {}

    public static final int AURA = 0, COUNT = 1;

    public static final int U = 24;

    private static final String HEAD = "uniform shader noise;\nuniform shader field;\nuniform float u[24];\n";

    public static final String[] SRC = {
            // AURA：护身死气。field 的 r 是浓度、gb 是流速；细丝用噪声顺着流速推着走（两份错开半拍交替，不会越拉越长）
            // u0 每单位多少格 u1,2 脚底所在格 u3 时间 u4-6 魂火色 u7 不透明度 u8 呼吸 u9 前景层 u10 夜色
            HEAD
                    + "half4 main(float2 p) {\n"
                    + "  float2 q = p * u[0] + float2(u[1], u[2]);\n"
                    + "  float3 f = (field.eval(q + float2(0.55, 0.3)).rgb + field.eval(q + float2(-0.3, 0.55)).rgb\n"
                    + "      + field.eval(q + float2(-0.55, -0.3)).rgb + field.eval(q + float2(0.3, -0.55)).rgb) * 0.25;\n"
                    + "  if (f.r < 0.006) return half4(0.0);\n"
                    + "  float2 vel = (f.gb - 0.5) * 2.0;\n"
                    + "  float a = fract(u[3] * 0.9), b = fract(u[3] * 0.9 + 0.5);\n"
                    + "  float w = abs(1.0 - 2.0 * a);\n"
                    + "  float2 s = p * 0.55;\n"
                    + "  float2 n1 = noise.eval(s - vel * 330.0 * a).rg;\n"
                    + "  float2 n2 = noise.eval(s + float2(97.0, 41.0) - vel * 330.0 * b).rg;\n"
                    + "  float2 n = mix(n1, n2, w);\n"
                    + "  float2 base = p * 0.92 + (n - 0.5) * 46.0;\n"
                    // 顺着流向各取三点求平均，噪声被拉成丝
                    + "  float2 dir = vel / (length(vel) + 0.06) * 6.5;\n"
                    + "  float2 qa = base - vel * 420.0 * a, qb = base + float2(53.0, 17.0) - vel * 420.0 * b;\n"
                    + "  float h1 = (noise.eval(qa).g + noise.eval(qa + dir).g + noise.eval(qa - dir).g) / 3.0;\n"
                    + "  float h2 = (noise.eval(qb).g + noise.eval(qb + dir).g + noise.eval(qb - dir).g) / 3.0;\n"
                    + "  float h = mix(h1, h2, w);\n"
                    + "  float ridge = 1.0 - abs(h - 0.5) * 3.4;\n"
                    + "  float dens = f.r * 1.25;\n"
                    + "  float cut = 1.0 - dens * (0.72 + 0.5 * n.x);\n"
                    + "  float e = ridge * 0.62 + n.y * 0.38 - cut;\n"
                    + "  float al = smoothstep(0.0, 0.30, e) * smoothstep(0.0, 0.10, dens);\n"
                    + "  float core = smoothstep(0.22, 0.85, e);\n"
                    + "  float rim = exp(-abs(e - 0.12) * 12.0);\n"
                    + "  float3 soul = float3(u[4], u[5], u[6]);\n"
                    + "  float3 pale = mix(soul, float3(1.0), 0.38);\n"
                    + "  float3 deep = soul * 0.24 + float3(0.02, 0.012, 0.045);\n"
                    + "  float3 c = mix(mix(soul * 0.72, pale, 0.25 + 0.4 * ridge), deep, core * 0.9);\n"
                    + "  c = mix(c, pale, rim * (0.22 + 0.18 * u[8]));\n"
                    + "  al *= mix(0.60, 0.88, core) * u[7];\n"
                    + "  al *= mix(1.0, 0.5 * smoothstep(-70.0, 0.0, p.y), u[9]);\n"
                    + "  c += soul * u[10] * 0.25 * (1.0 - core);\n"
                    + "  return half4(half3(c * al), al);\n"
                    + "}\n",
    };
}
