package io.github.capsopasme.snowyhitch.game;

/**
 * AGSL 着色器。每个像素只查几次噪声贴图，不在片元里现算噪声，省电也不掉帧。
 * 参数统一放在 u[] 里；noise 是 256×256 的可平铺噪声（r 大块、g 中等、b 细颗粒）。
 */
public final class Shaders {
    private Shaders() {}

    public static final int SKY = 0, SNOW = 1, AVALANCHE = 2, BLOOM = 3, MIST = 4, COUNT = 5;

    public static final int U = 24;

    private static final String HEAD = "uniform shader noise;\nuniform float u[24];\n";

    public static final String[] SRC = {
            // SKY：宣纸底、天顶晕染、日月
            // u0-2 纸色 u3-5 天色 u6 晕染高度 u7,8 日月位置 u9 半径 u10-12 日月色 u13 夜色程度 u14 横移
            HEAD
                    + "half4 main(float2 p) {\n"
                    + "  float3 c = float3(u[0], u[1], u[2]);\n"
                    + "  float3 wash = float3(u[3], u[4], u[5]);\n"
                    + "  float n1 = noise.eval(p * 0.22 + float2(u[14], 0.0)).r;\n"
                    + "  float3 n2 = noise.eval(p * 0.9 + float2(u[14] * 1.7, 40.0)).rgb;\n"
                    + "  float h = p.y / u[6] + (n1 - 0.5) * 0.9 + (n2.g - 0.5) * 0.18;\n"
                    + "  float w = 1.0 - smoothstep(0.0, 1.0, h);\n"
                    + "  float edge = exp(-abs(h - 0.62) * 22.0) * 0.10;\n"
                    + "  c = mix(c, wash, clamp(w * 0.9 + edge, 0.0, 1.0));\n"
                    + "  float2 d = p - float2(u[7], u[8]);\n"
                    + "  float r = length(d) + (n2.g - 0.5) * 3.0;\n"
                    + "  float3 sun = float3(u[10], u[11], u[12]);\n"
                    + "  float halo = exp(-max(r - u[9], 0.0) / (u[9] * 0.9)) * (0.22 + 0.1 * u[13]);\n"
                    + "  c = mix(c, sun, halo);\n"
                    + "  float disc = 1.0 - smoothstep(u[9] - 1.2, u[9] + 1.2, r);\n"
                    + "  c = mix(c, sun * (0.93 + 0.14 * n2.r), disc * 0.94);\n"
                    + "  float star = smoothstep(0.93, 0.99, noise.eval(p * 0.61).b);\n"
                    + "  c += star * u[13] * 0.55 * (1.0 - smoothstep(120.0, 380.0, p.y));\n"
                    + "  c *= 1.0 - (noise.eval(p * 1.9).b - 0.5) * 0.035;\n"
                    + "  return half4(c, 1.0);\n"
                    + "}\n",
            // SNOW：雪坡。大面积留白，顺坡几道淡墨。u0-2 雪色 u3-5 阴影 u6 镜头x u7 镜头y减去坡度项
            HEAD
                    + "half4 main(float2 p) {\n"
                    + "  float2 q = float2(p.x + u[6], (p.y + u[7] - p.x * 0.27) * 3.2);\n"
                    + "  float a = noise.eval(q * 0.14).r;\n"
                    + "  float b = noise.eval(q * 0.55 + float2(37.0, 91.0)).g;\n"
                    + "  float t = smoothstep(0.50, 0.80, a * 0.8 + b * 0.3);\n"
                    + "  float edge = exp(-abs(a * 0.8 + b * 0.3 - 0.57) * 70.0) * 0.22;\n"
                    + "  float3 c = mix(float3(u[0], u[1], u[2]), float3(u[3], u[4], u[5]), t * 0.6 + edge);\n"
                    + "  c *= 1.0 - (noise.eval(q * float2(1.3, 0.4)).b - 0.5) * 0.05;\n"
                    + "  return half4(c, 1.0);\n"
                    + "}\n",
            // AVALANCHE：泼墨雪崩。u0 浪头x u1 浪头处地面y u2 地面斜率 u3 时间 u4-6 雪色 u7-9 墨色 u10 高度
            HEAD
                    + "half4 main(float2 p) {\n"
                    + "  float t = u[3];\n"
                    + "  float d = u[0] - p.x;\n"
                    + "  float h = u[1] + u[2] * (p.x - u[0]) - p.y;\n"
                    + "  float wx = noise.eval(p * 0.45 + float2(-t * 75.0, t * 16.0)).r - 0.5;\n"
                    + "  float wy = noise.eval(p * 0.45 + float2(t * 33.0, -t * 52.0)).g - 0.5;\n"
                    + "  float2 q = p + float2(wx, wy) * 110.0;\n"
                    + "  float a = noise.eval(q * 0.7 + float2(-t * 100.0, t * 30.0)).r;\n"
                    + "  float b = noise.eval(q * 1.9 + float2(-t * 260.0, -t * 70.0)).g;\n"
                    + "  float top = u[10] * (1.0 - exp(-max(d + 30.0, 0.0) / 150.0));\n"
                    + "  float e = top - h + (a - 0.5) * 190.0 + (b - 0.5) * 70.0;\n"
                    + "  float inside = smoothstep(-3.0, 9.0, e) * smoothstep(-26.0, 20.0, d + (a - 0.5) * 150.0 + (b - 0.5) * 50.0);\n"
                    + "  inside *= smoothstep(-70.0, -20.0, h);\n"
                    + "  float wisp = smoothstep(-60.0, 4.0, e) * smoothstep(0.46, 0.8, b) * smoothstep(-60.0, 40.0, d) * 0.55;\n"
                    + "  float rim = exp(-abs(e - 13.0) / 8.0) * 0.82;\n"
                    + "  float rim2 = exp(-abs(e - 82.0 - (b - 0.5) * 90.0) / 9.0) * 0.48;\n"
                    + "  float rim3 = exp(-abs(e - 190.0 - (a - 0.5) * 150.0) / 14.0) * 0.40;\n"
                    + "  float body = smoothstep(0.46, 0.78, a * 0.55 + b * 0.55) * 0.55;\n"
                    + "  float deep = smoothstep(90.0, 520.0, d) * 0.42;\n"
                    + "  float ink = clamp(rim + rim2 + rim3 + body * smoothstep(20.0, 90.0, e) + deep, 0.0, 0.85);\n"
                    + "  float3 c = mix(float3(u[4], u[5], u[6]), float3(u[7], u[8], u[9]), ink);\n"
                    + "  float3 wc = mix(float3(u[4], u[5], u[6]), float3(u[7], u[8], u[9]), 0.22);\n"
                    + "  float al = max(inside, wisp);\n"
                    + "  c = mix(wc, c, clamp(inside / max(al, 0.001), 0.0, 1.0));\n"
                    + "  return half4(c * al, al);\n"
                    + "}\n",
            // BLOOM：墨在纸上晕开（转场）。u0,1 中心 u2 半径 u3-5 颜色 u6 不透明度
            HEAD
                    + "half4 main(float2 p) {\n"
                    + "  float a = noise.eval(p * 0.42).r;\n"
                    + "  float b = noise.eval(p * 1.6 + float2(70.0, 11.0)).g;\n"
                    + "  float r = length(p - float2(u[0], u[1])) + (a - 0.5) * 330.0 + (b - 0.5) * 90.0;\n"
                    + "  float e = u[2] - r;\n"
                    + "  float al = smoothstep(-4.0, 60.0, e) + smoothstep(-90.0, 0.0, e) * smoothstep(0.55, 0.8, b) * 0.5;\n"
                    + "  al = clamp(al, 0.0, 1.0) * u[6];\n"
                    + "  float ring = exp(-abs(e - 26.0) / 16.0) * 0.16;\n"
                    + "  float3 c = float3(u[3], u[4], u[5]) * (1.0 - ring - (a - 0.5) * 0.08);\n"
                    + "  return half4(c * al, al);\n"
                    + "}\n",
            // MIST：山脚的云气。u0 中线y u1 半高 u2-4 颜色 u5 不透明度 u6 横移
            HEAD
                    + "half4 main(float2 p) {\n"
                    + "  float a = noise.eval(float2(p.x * 0.16 + u[6], p.y * 0.7)).r;\n"
                    + "  float b = noise.eval(float2(p.x * 0.6 + u[6] * 2.0, p.y * 1.8 + 90.0)).g;\n"
                    + "  float v = 1.0 - abs(p.y - u[0]) / u[1];\n"
                    + "  float al = smoothstep(0.0, 0.9, v + (a - 0.5) * 1.5 + (b - 0.5) * 0.4) * u[5] * smoothstep(0.0, 0.25, v);\n"
                    + "  return half4(float3(u[2], u[3], u[4]) * al, al);\n"
                    + "}\n",
    };
}
