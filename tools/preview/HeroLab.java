package io.github.capsopasme.snowyhitch.game;

import java.io.*;

/** 只看主角：把各个动作按时间摆成联系表。用法：java HeroLab frames.bin [动作名] */
public class HeroLab {
    interface Pen {
        void frame(Gfx g, HeroRig rig);
    }

    static HeroRig rig;
    static Assets as;
    static final Aura aura = new Aura();
    static final float[] vents = new float[400];
    static float lastB;

    static void up(float dt) {
        rig.update(dt);
        int n = rig.vents(vents);
        for (int i = 0; i < n; i += 5) {
            vents[i] *= SC;
            vents[i + 1] *= SC;
        }
        float b = rig.breath(), rate = (b - lastB) / dt / 6;
        lastB = b;
        HeroRig.Cue c = rig.cue;
        aura.update(dt, vents, n, -30 - c.vx * 0.30f, -c.vy * 0.4f, rate, 1, 0, -60 * SC);
    }

    static final float SC = 1.2f;

    static void cue(int state, float st, float speed, float vx, float vy) {
        HeroRig.Cue c = rig.cue;
        c.state = state;
        c.stateT = st;
        c.speed = speed;
        c.vx = vx;
        c.vy = vy;
        c.slope = 0;
    }

    static void step(float dt) {
        int n = Math.max(1, Math.round(dt * 120));
        for (int i = 0; i < n; i++) up(1f / 120);
    }

    static void cell(Gfx g, int i, int cols, float w, float h, float scale) {
        float cx = (i % cols + 0.62f) * w, cy = (i / cols + 0.86f) * h;
        g.save();
        g.translate(cx, cy);
        g.scale(scale, scale);
        g.line(-w / scale * 0.6f, 0, w / scale * 0.36f, 0, 1.2f, 0xFF2D2D26);
        g.scale(1 / SC, 1 / SC);
        aura.draw(g, 0xFF8E4BFF, 1, rig.breath(), as.noise, false, 0);
        g.scale(SC, SC);
        rig.draw(g, 0xFFFFFFFF, 0xFF8E4BFF);
        g.scale(1 / SC, 1 / SC);
        aura.draw(g, 0xFF8E4BFF, 1, rig.breath(), as.noise, true, 0);
        g.restore();
    }

    public static void main(String[] a) throws Exception {
        DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(a[0])));
        out.writeInt(1600);
        as = Assets.bake(n -> new Tex(n, 1, 1));
        java.lang.reflect.Constructor<?> made = Class.forName("RecordGfx").getDeclaredConstructor(DataOutputStream.class);
        made.setAccessible(true);
        Object rec = made.newInstance(out);
        Gfx g = (Gfx) rec;
        java.lang.reflect.Method end = rec.getClass().getDeclaredMethod("end", String.class);
        end.setAccessible(true);
        String only = a.length > 1 ? a[1] : "";
        rig = new HeroRig();
        rig.bind(as);

        if ("smoke".contains(only)) {
            g.rect(0, 0, 1600, 720, 0xFFF7F4E1);
            cue(HeroRig.IDLE, 1, 0, 0, 0);
            step(2.4f);
            for (int k = 0; k < 600 && rig.breath() < 0.98f; k++) up(1f / 120);
            cell(g, 0, 3, 533, 720, 3.1f);
            for (int k = 0; k < 600 && rig.breath() > -0.9f; k++) up(1f / 120);
            cell(g, 1, 3, 533, 720, 3.1f);
            cue(HeroRig.RUN, 1, 700, 700, 0);
            step(1.5f);
            cell(g, 2, 3, 533, 720, 3.1f);
            end.invoke(rec, "smoke");
        }
        if ("fast".contains(only)) {
            g.rect(0, 0, 1600, 720, 0xFFF7F4E1);
            rig.reset();
            cue(HeroRig.RUN, 1, 620, 620, 0);
            step(1.5f);
            float v = 620;
            for (int i = 0; i < 8; i++) {
                for (int k = 0; k < 16; k++) {
                    v += (1380 - v) * 0.035f;
                    cue(HeroRig.RUN, 1, v, v, 0);
                    up(1f / 120);
                }
                cell(g, i, 4, 400, 360, 2.3f);
            }
            end.invoke(rec, "fast");
        }
        if ("run".contains(only)) {
            g.rect(0, 0, 1600, 720, 0xFFF7F4E1);
            cue(HeroRig.RUN, 1, 620, 620, 0);
            step(1.5f);
            float cyc = HeroRig.stride(620) * Scene.HERO / 620;
            for (int i = 0; i < 8; i++) {
                cell(g, i, 4, 400, 360, 2.3f);
                for (int k = 0; k < 10; k++) up(cyc / 80);
            }
            end.invoke(rec, "run");
        }
        if ("air".contains(only)) {
            g.rect(0, 0, 1600, 720, 0xFFF7F4E1);
            rig.reset();
            cue(HeroRig.RUN, 1, 620, 620, 0);
            step(1);
            float vy = -760;
            for (int i = 0; i < 8; i++) {
                for (int k = 0; k < 14; k++) {
                    vy += 1900f / 120;
                    cue(HeroRig.AIR, 0.1f, 620, 620, vy);
                    rig.cue.floor = 90;
                    up(1f / 120);
                }
                cell(g, i, 4, 400, 360, 2.3f);
            }
            end.invoke(rec, "air");
        }
        if ("moves".contains(only)) {
            g.rect(0, 0, 1600, 720, 0xFFF7F4E1);
            int i = 0;
            rig.cue.floor = 0;
            for (int s = 0; s < 4; s++) {
                rig.reset();
                int[] st = {HeroRig.FLIP, HeroRig.SLIDE, HeroRig.DIVE, HeroRig.HURT};
                cue(HeroRig.RUN, 1, 620, 620, 0);
                step(0.8f);
                float vy = s == 0 ? -500 : s == 2 ? 1500 : 0;
                for (int k = 0; k < (s == 0 ? 20 : 30); k++) {
                    cue(st[s], k / 120f, 620, 620, vy);
                    if (s == 0 || s == 2) rig.cue.floor = 90;
                    else rig.cue.floor = 0;
                    up(1f / 120);
                }
                cell(g, i++, 4, 400, 360, 2.3f);
            }
            rig.cue.floor = 0;
            int[] o = {HeroRig.IDLE, HeroRig.GRIND, HeroRig.RIDE, HeroRig.HANG};
            for (int s = 0; s < 4; s++) {
                rig.reset();
                cue(o[s], 2, s == 0 ? 0 : 700, s == 0 ? 0 : 700, 0);
                step(1.6f);
                cell(g, i++, 4, 400, 360, 2.3f);
            }
            end.invoke(rec, "moves");
        }
        if ("swing".contains(only)) {
            g.rect(0, 0, 1600, 1080, 0xFFF7F4E1);
            for (int s = 0; s < 3; s++) {
                rig.reset();
                cue(HeroRig.RUN, 1, 620, 620, 0);
                step(0.8f);
                rig.cue.swing = s;
                for (int i = 0; i < 6; i++) {
                    for (int k = 0; k < 6; k++) {
                        rig.cue.swingT = (i * 6 + k) / 120f;
                        up(1f / 120);
                    }
                    g.save();
                    g.translate(0, s * 240);
                    cell(g, i, 6, 266, 240, 1.6f);
                    g.restore();
                }
                rig.cue.swing = -1;
            }
            end.invoke(rec, "swing");
        }
        out.close();
    }
}
