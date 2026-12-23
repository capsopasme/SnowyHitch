package io.github.capsopasme.snowyhitch.game;

/**
 * 小型笔墨栅格器：晕染（不规则边缘、积墨边）和毛笔笔触（粗细变化、飞白）。
 * 坐标用游戏里的设计单位，内部按 s 倍分辨率绘制，最后导出成贴图。纯 Java，手机和电脑结果一致。
 */
final class Ink {
    final int w, h;
    private final float s, left, top;
    private final float[] pr, pg, pb, pa; // 预乘
    private final float[] mask, along, across;
    private float alphaLock; // >0 时只画在已有墨迹上

    Ink(float l, float t, float r, float b, float scale) {
        this.s = scale;
        this.left = l;
        this.top = t;
        this.w = Math.max(1, (int) Math.ceil((r - l) * scale));
        this.h = Math.max(1, (int) Math.ceil((b - t) * scale));
        int n = w * h;
        pr = new float[n];
        pg = new float[n];
        pb = new float[n];
        pa = new float[n];
        mask = new float[n];
        along = new float[n];
        across = new float[n];
    }

    /** 之后的笔画只落在已有墨迹范围内（画衣纹、毛色时不出界） */
    Ink inside(boolean on) {
        alphaLock = on ? 1 : 0;
        return this;
    }

    private void put(int i, int color, float al) {
        if (alphaLock > 0) al *= pa[i];
        if (al <= 0.002f) return;
        if (al > 1) al = 1;
        float k = 1 - al;
        pr[i] = ((color >> 16) & 255) / 255f * al + pr[i] * k;
        pg[i] = ((color >> 8) & 255) / 255f * al + pg[i] * k;
        pb[i] = (color & 255) / 255f * al + pb[i] * k;
        if (alphaLock == 0) pa[i] = al + pa[i] * k;
    }

    // ---------------------------------------------------------------- 晕染

    /**
     * 多边形晕染。edge 为积墨边强度，mottle 为浓淡斑驳，rough 为边缘抖动（设计单位），
     * alphaBottom 可做上浓下淡。
     */
    Ink wash(float[] poly, int color, float alpha, float alphaBottom, float edge, float mottle, float rough, int seed) {
        float minX = 1e9f, minY = 1e9f, maxX = -1e9f, maxY = -1e9f;
        int n = poly.length / 2;
        for (int i = 0; i < n; i++) {
            minX = Math.min(minX, poly[i * 2]);
            maxX = Math.max(maxX, poly[i * 2]);
            minY = Math.min(minY, poly[i * 2 + 1]);
            maxY = Math.max(maxY, poly[i * 2 + 1]);
        }
        float pad = rough + 1.5f;
        int x0 = Math.max(0, (int) ((minX - pad - left) * s)), x1 = Math.min(w - 1, (int) ((maxX + pad - left) * s) + 1);
        int y0 = Math.max(0, (int) ((minY - pad - top) * s)), y1 = Math.min(h - 1, (int) ((maxY + pad - top) * s) + 1);
        float aa = 0.75f / s;
        float edgeW = Math.max(1.2f, Math.min(maxX - minX, maxY - minY) * 0.09f);
        for (int py = y0; py <= y1; py++) {
            for (int px = x0; px <= x1; px++) {
                float x = left + (px + 0.5f) / s, y = top + (py + 0.5f) / s;
                float qx = x, qy = y;
                if (rough > 0) {
                    qx += (Noise.fbm(x * 0.21f, y * 0.21f, 3, seed) - 0.5f) * rough * 3;
                    qy += (Noise.fbm(x * 0.21f + 40, y * 0.21f, 3, seed + 5) - 0.5f) * rough * 3;
                }
                boolean in = false;
                float best = 1e9f;
                for (int i = 0, j = n - 1; i < n; j = i++) {
                    float ax = poly[i * 2], ay = poly[i * 2 + 1], bx = poly[j * 2], by = poly[j * 2 + 1];
                    if ((ay > qy) != (by > qy) && qx < (bx - ax) * (qy - ay) / (by - ay) + ax) in = !in;
                    float dx = bx - ax, dy = by - ay;
                    float t = ((qx - ax) * dx + (qy - ay) * dy) / (dx * dx + dy * dy + 1e-6f);
                    t = t < 0 ? 0 : t > 1 ? 1 : t;
                    float ex = qx - ax - dx * t, ey = qy - ay - dy * t;
                    best = Math.min(best, ex * ex + ey * ey);
                }
                float sd = (float) Math.sqrt(best) * (in ? 1 : -1);
                float cov = Noise.smooth(-aa, aa, sd);
                if (cov <= 0) continue;
                float v = maxY > minY ? (y - minY) / (maxY - minY) : 0;
                float al = alpha + (alphaBottom - alpha) * Math.max(0, Math.min(1, v));
                al *= 1 + edge * (float) Math.exp(-Math.max(0, sd) / edgeW);
                if (mottle > 0) al *= 1 + mottle * (Noise.fbm(x * 0.09f, y * 0.09f, 4, seed + 9) - 0.5f) * 2.4f;
                put(py * w + px, color, al * cov);
            }
        }
        return this;
    }

    Ink wash(float[] poly, int color, float alpha, float edge, float mottle, float rough, int seed) {
        return wash(poly, color, alpha, alpha, edge, mottle, rough, seed);
    }

    /** 实心墨块（边缘略毛） */
    Ink blob(float cx, float cy, float rx, float ry, int color, float alpha, float rough, int seed) {
        return wash(ellipse(cx, cy, rx, ry, 0), color, alpha, 0.15f, 0.08f, rough, seed);
    }

    static float[] ellipse(float cx, float cy, float rx, float ry, float rot) {
        int n = 28;
        float[] p = new float[n * 2];
        float c = (float) Math.cos(rot), sn = (float) Math.sin(rot);
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n;
            float ex = (float) Math.cos(a) * rx, ey = (float) Math.sin(a) * ry;
            p[i * 2] = cx + ex * c - ey * sn;
            p[i * 2 + 1] = cy + ex * sn + ey * c;
        }
        return p;
    }

    // ---------------------------------------------------------------- 笔触

    /** 二次曲线采样成折线 */
    static float[] quad(float x0, float y0, float cx, float cy, float x1, float y1) {
        int n = 14;
        float[] p = new float[(n + 1) * 2];
        for (int i = 0; i <= n; i++) {
            float t = i / (float) n, k = 1 - t;
            p[i * 2] = k * k * x0 + 2 * k * t * cx + t * t * x1;
            p[i * 2 + 1] = k * k * y0 + 2 * k * t * cy + t * t * y1;
        }
        return p;
    }

    static float[] cubic(float x0, float y0, float ax, float ay, float bx, float by, float x1, float y1) {
        int n = 20;
        float[] p = new float[(n + 1) * 2];
        for (int i = 0; i <= n; i++) {
            float t = i / (float) n, k = 1 - t;
            float a = k * k * k, b = 3 * k * k * t, c = 3 * k * t * t, d = t * t * t;
            p[i * 2] = a * x0 + b * ax + c * bx + d * x1;
            p[i * 2 + 1] = a * y0 + b * ay + c * by + d * y1;
        }
        return p;
    }

    /** 毛笔：w0 起笔宽、wm 中段宽、w1 收笔宽；dry 0~1 为飞白程度 */
    Ink stroke(float[] pts, float w0, float wm, float w1, int color, float alpha, float dry, int seed) {
        int n = pts.length / 2;
        float len = 0;
        for (int i = 1; i < n; i++) len += (float) Math.hypot(pts[i * 2] - pts[i * 2 - 2], pts[i * 2 + 1] - pts[i * 2 - 1]);
        if (len <= 0) len = 0.001f;
        float mid = 2 * wm - (w0 + w1) * 0.5f;
        float aa = 1f / s;
        float cum = 0;
        int bx0 = w, by0 = h, bx1 = -1, by1 = -1;
        for (int i = 1; i < n; i++) {
            float ax = pts[i * 2 - 2], ay = pts[i * 2 - 1], cx = pts[i * 2], cy = pts[i * 2 + 1];
            float dx = cx - ax, dy = cy - ay;
            float seg = (float) Math.hypot(dx, dy);
            float reach = Math.max(w0, Math.max(wm, w1)) * 0.5f + 2;
            int x0 = Math.max(0, (int) ((Math.min(ax, cx) - reach - left) * s));
            int x1 = Math.min(w - 1, (int) ((Math.max(ax, cx) + reach - left) * s) + 1);
            int y0 = Math.max(0, (int) ((Math.min(ay, cy) - reach - top) * s));
            int y1 = Math.min(h - 1, (int) ((Math.max(ay, cy) + reach - top) * s) + 1);
            for (int py = y0; py <= y1; py++) {
                for (int px = x0; px <= x1; px++) {
                    float x = left + (px + 0.5f) / s, y = top + (py + 0.5f) / s;
                    float t = ((x - ax) * dx + (y - ay) * dy) / (seg * seg + 1e-6f);
                    t = t < 0 ? 0 : t > 1 ? 1 : t;
                    float ex = x - ax - dx * t, ey = y - ay - dy * t;
                    float d = (float) Math.sqrt(ex * ex + ey * ey);
                    float u = (cum + seg * t) / len;
                    float k = 1 - u;
                    float half = 0.5f * (k * k * w0 + 2 * k * u * mid + u * u * w1);
                    float jitter = (Noise.value(x * 0.55f, y * 0.55f, seed) - 0.5f) * Math.min(1.6f, half * 0.45f);
                    float cov = (half + jitter - d) / aa + 0.5f;
                    if (cov <= 0) continue;
                    if (cov > 1) cov = 1;
                    int idx = py * w + px;
                    if (cov > mask[idx]) {
                        mask[idx] = cov;
                        along[idx] = cum + seg * t;
                        float side = (dx * (y - ay) - dy * (x - ax)) >= 0 ? 1 : -1;
                        across[idx] = side * d / (half + 0.01f);
                        bx0 = Math.min(bx0, px);
                        bx1 = Math.max(bx1, px);
                        by0 = Math.min(by0, py);
                        by1 = Math.max(by1, py);
                    }
                }
            }
            cum += seg;
        }
        float width = Math.max(1, wm);
        for (int py = by0; py <= by1; py++) {
            for (int px = bx0; px <= bx1; px++) {
                int i = py * w + px;
                float cov = mask[i];
                if (cov <= 0) continue;
                mask[i] = 0;
                if (dry > 0) {
                    float streak = Noise.value(across[i] * Math.max(2.5f, width * 0.45f) + 50, along[i] * 0.045f, seed + 3);
                    float thr = dry * (0.35f + 0.65f * Noise.smooth(0.05f, 1f, along[i] / len));
                    cov *= Noise.smooth(thr - 0.12f, thr + 0.12f, streak);
                }
                float tone = 0.9f + 0.2f * Noise.value(along[i] * 0.08f, across[i] * 1.5f, seed + 7);
                put(i, color, alpha * cov * tone);
            }
        }
        return this;
    }

    Ink line(float x0, float y0, float x1, float y1, float width, int color, float alpha, int seed) {
        return stroke(new float[]{x0, y0, x1, y1}, width, width, width, color, alpha, 0, seed);
    }

    /** 闭合轮廓的细墨线（线描） */
    Ink outline(float[] poly, float width, int color, float alpha, int seed) {
        float[] p = new float[poly.length + 2];
        System.arraycopy(poly, 0, p, 0, poly.length);
        p[poly.length] = poly[0];
        p[poly.length + 1] = poly[1];
        return stroke(p, width, width * 1.15f, width * 0.7f, color, alpha, 0.12f, seed);
    }

    // ---------------------------------------------------------------- 导出

    Tex tex() {
        int n = w * h;
        int[] out = new int[n];
        for (int i = 0; i < n; i++) {
            float a = pa[i];
            if (a <= 0.002f) continue;
            if (a > 1) a = 1;
            int r = Math.min(255, (int) (pr[i] / a * 255 + 0.5f));
            int g = Math.min(255, (int) (pg[i] / a * 255 + 0.5f));
            int b = Math.min(255, (int) (pb[i] / a * 255 + 0.5f));
            out[i] = ((int) (a * 255 + 0.5f) << 24) | (r << 16) | (g << 8) | b;
        }
        return new Tex(w, h, out);
    }

    /** 只取墨的浓度，绘制时再着色 */
    Tex mono() {
        int n = w * h;
        byte[] out = new byte[n];
        for (int i = 0; i < n; i++) out[i] = (byte) (Math.min(1, pa[i]) * 255 + 0.5f);
        return new Tex(w, h, out);
    }

    Sprite sprite() {
        return new Sprite(tex(), left, top, w / s, h / s);
    }

    Sprite monoSprite() {
        return new Sprite(mono(), left, top, w / s, h / s);
    }
}
