#!/usr/bin/env python3
"""合成全部音乐与音效（原创，不使用任何现成素材）。输出到 app/src/main/res/raw/*.ogg
用法：python3 tools/audio/make_audio.py   需要 numpy 和带 libvorbis 的 ffmpeg"""
import os, subprocess, tempfile, wave
import numpy as np

SR = 32000
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'app', 'src', 'main', 'res', 'raw')
rng = np.random.default_rng(20261223)  # 固定种子：每次生成的结果一致


def T(sec):
    return np.arange(int(SR * sec)) / SR


def midi(n):
    return 440.0 * 2 ** ((n - 69) / 12)


def env(n, attack, decay):
    t = np.arange(n) / SR
    e = np.exp(-t / decay)
    a = int(SR * attack)
    if a > 1:
        e[:a] *= np.linspace(0, 1, a)
    r = min(n, int(SR * 0.012))
    e[-r:] *= np.linspace(1, 0, r)
    return e


def sweep(f0, f1, sec, shape=1.0):
    t = T(sec)
    f = f0 + (f1 - f0) * (t / sec) ** shape
    return np.sin(2 * np.pi * np.cumsum(f) / SR)


def noise(sec):
    return rng.uniform(-1, 1, int(SR * sec))


def lowpass(x, cutoff):
    a = 1 - np.exp(-2 * np.pi * cutoff / SR)
    y = np.empty_like(x)
    s = 0.0
    for i, v in enumerate(x):
        s += a * (v - s)
        y[i] = s
    return y


def highpass(x, cutoff):
    return x - lowpass(x, cutoff)


def marimba(n, sec, vol=1.0):
    t = T(sec)
    f = midi(n)
    s = np.sin(2 * np.pi * f * t) * np.exp(-t / (sec * 0.45))
    s += 0.35 * np.sin(2 * np.pi * f * 3.98 * t) * np.exp(-t / 0.04)
    s += 0.15 * np.sin(2 * np.pi * f * 2 * t) * np.exp(-t / 0.12)
    a = int(SR * 0.004)
    s[:a] *= np.linspace(0, 1, a)
    s[-200:] *= np.linspace(1, 0, 200)
    return s * vol


def glock(n, sec=0.6, vol=1.0):
    t = T(sec)
    f = midi(n)
    s = np.sin(2 * np.pi * f * t) * np.exp(-t / 0.22)
    s += 0.4 * np.sin(2 * np.pi * f * 2.76 * t) * np.exp(-t / 0.07)
    s[:64] *= np.linspace(0, 1, 64)
    s[-200:] *= np.linspace(1, 0, 200)
    return s * vol


def mix(length, parts):
    out = np.zeros(int(SR * length))
    for at, sig in parts:
        i = int(SR * at)
        j = min(len(out), i + len(sig))
        out[i:j] += sig[:j - i]
    return out


def save(name, x, peak=0.85):
    x = np.asarray(x, dtype=np.float64)
    m = np.max(np.abs(x)) or 1
    x = x / m * peak
    pcm = (x * 32767).astype('<i2')
    fd, path = tempfile.mkstemp(suffix='.wav')
    os.close(fd)
    with wave.open(path, 'wb') as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(pcm.tobytes())
    subprocess.run(['ffmpeg', '-y', '-v', 'error', '-i', path, '-c:a', 'libvorbis', '-q:a', '3',
                    '-map_metadata', '-1', '-fflags', '+bitexact', '-flags:a', '+bitexact',
                    os.path.join(OUT, name + '.ogg')], check=True)
    os.remove(path)


# ------------------------------------------------------------------ 背景音乐
def music():
    bpm = 116
    beat = 60 / bpm
    eighth = beat / 2
    bars = 16
    total = int(SR * beat * 4 * bars)
    out = np.zeros(total)

    def put(at, sig):  # 超出末尾的尾音绕回开头，循环无缝
        i = int(SR * at) % total
        idx = (np.arange(len(sig)) + i) % total
        np.add.at(out, idx, sig)

    D, A, Bm, G, Fsm, Em = [62, 66, 69], [61, 64, 69], [62, 66, 71], [62, 67, 71], [61, 66, 69], [64, 67, 71]
    chords = [D, A, Bm, G, D, Fsm, G, A, Bm, G, D, A, G, D, Em, A]
    roots = [38, 45, 47, 43, 38, 42, 43, 45, 47, 43, 38, 45, 43, 42, 40, 45]
    # 旋律按八分音符排列，0 为休止
    melody = [
        [74, 0, 78, 81, 0, 78, 76, 74], [73, 0, 76, 0, 81, 0, 76, 0], [74, 0, 71, 74, 78, 0, 76, 74], [71, 0, 74, 0, 79, 78, 76, 0],
        [74, 0, 78, 81, 0, 83, 81, 78], [81, 0, 78, 0, 73, 0, 78, 0], [79, 0, 78, 76, 0, 74, 71, 74], [76, 0, 0, 73, 76, 78, 76, 73],
        [83, 0, 81, 78, 0, 74, 78, 0], [79, 0, 83, 0, 81, 79, 78, 0], [78, 0, 81, 86, 0, 81, 78, 76], [76, 0, 73, 0, 69, 73, 76, 0],
        [71, 74, 79, 0, 83, 0, 81, 79], [78, 0, 74, 0, 69, 74, 78, 0], [76, 79, 83, 0, 79, 76, 74, 0], [73, 0, 76, 0, 81, 0, 0, 0],
    ]
    for b in range(bars):
        t0 = b * beat * 4
        for k, n in enumerate(melody[b]):
            if n:
                put(t0 + k * eighth, marimba(n, 0.55, 0.42))
                if b >= 8 and k % 4 == 0:
                    put(t0 + k * eighth, glock(n + 12, 0.7, 0.09))
        # 铺底和弦
        length = beat * 4 + 0.25
        t = T(length)
        pad = np.zeros(len(t))
        for n in chords[b]:
            f = midi(n - 12)
            pad += np.sin(2 * np.pi * f * t) + 0.5 * np.sin(2 * np.pi * f * 1.004 * t) + 0.12 * np.sin(2 * np.pi * f * 2 * t)
        e = np.minimum(1, t / 0.18) * np.minimum(1, (length - t) / 0.3)
        put(t0, pad * e * 0.035)
        # 分解和弦
        for k in range(8):
            n = chords[b][[0, 1, 2, 1][k % 4]]
            put(t0 + k * eighth, marimba(n, 0.3, 0.09))
        # 贝斯
        for k, off in enumerate([0, 1.5, 2, 3]):
            n = roots[b] + (7 if k == 3 else 0)
            tt = T(beat * 0.7)
            f = midi(n)
            bass = (np.sin(2 * np.pi * f * tt) + 0.3 * np.sin(2 * np.pi * 2 * f * tt)) * env(len(tt), 0.008, 0.22)
            put(t0 + off * beat, bass * 0.27)
        # 鼓与雪橇铃
        for k in range(4):
            if k % 2 == 0:
                put(t0 + k * beat, sweep(130, 45, 0.16, 0.5) * env(int(SR * 0.16), 0.002, 0.06) * 0.34)
            else:
                put(t0 + k * beat, highpass(noise(0.09), 1800) * env(int(SR * 0.09), 0.001, 0.025) * 0.11)
        for k in range(8):
            tt = T(0.09)
            jingle = sum(np.sin(2 * np.pi * f * tt + rng.uniform(0, 6)) for f in (5200, 6350, 7700))
            jingle = (jingle * 0.3 + highpass(noise(0.09), 5000)) * env(len(tt), 0.002, 0.022)
            put(t0 + k * eighth, jingle * (0.06 if k % 2 else 0.028))
    save('music', np.tanh(out * 1.1), 0.8)


# ------------------------------------------------------------------ 音效
def slash(sec, f0, f1, bright):
    """一记破风：带通噪声扫频，前沿很陡"""
    n = int(SR * sec)
    x = highpass(lowpass(noise(sec), bright), 700)
    e = np.linspace(0, 1, n)
    e = np.where(e < 0.16, (e / 0.16) ** 2, np.exp(-(e - 0.16) * 6.5))
    return x * e * 1.5 + sweep(f0, f1, sec, 0.6) * e * 0.22


def sfx():
    n = int(SR * 0.22)
    save('sfx_jump', highpass(noise(0.22), 900) * env(n, 0.03, 0.07) * 0.6 + sweep(260, 620, 0.22) * env(n, 0.01, 0.07) * 0.5)
    n = int(SR * 0.26)
    save('sfx_airjump', sweep(330, 880, 0.26, 0.7) * env(n, 0.008, 0.07) + highpass(noise(0.26), 1200) * env(n, 0.03, 0.07) * 0.7, 0.7)
    n = int(SR * 0.2)
    save('sfx_land', lowpass(noise(0.2), 1100) * env(n, 0.002, 0.05) * 2 + sweep(120, 60, 0.2) * env(n, 0.002, 0.05) * 0.7)
    n = int(SR * 0.3)
    save('sfx_slide', highpass(lowpass(noise(0.3), 3600), 700) * env(n, 0.02, 0.12) + sweep(300, 130, 0.3) * env(n, 0.01, 0.06) * 0.3, 0.7)
    save('sfx_slash', slash(0.2, 900, 300, 5200), 0.7)
    # 命中：清脆的“啪”加一点木质短音，连击时整体升调
    n = int(SR * 0.3)
    save('sfx_kill', highpass(noise(0.3), 1800) * env(n, 0.001, 0.018) * 1.1 + sweep(210, 70, 0.3, 0.4) * env(n, 0.001, 0.07) * 1.2
         + mix(0.3, [(0.0, marimba(76, 0.28, 0.75)), (0.035, marimba(83, 0.26, 0.6))]), 0.92)
    n = int(SR * 0.4)
    t = T(0.4)
    ring = sum(np.sin(2 * np.pi * f * t) * np.exp(-t / d) * a for f, d, a in ((1870, 0.10, 0.6), (2790, 0.07, 0.45), (4210, 0.04, 0.35)))
    save('sfx_clang', ring + highpass(noise(0.4), 3000) * env(n, 0.001, 0.02), 0.8)
    n = int(SR * 0.3)
    save('sfx_stomp', sweep(150, 420, 0.3, 0.5) * env(n, 0.004, 0.09) + lowpass(noise(0.3), 900) * env(n, 0.002, 0.04) * 1.6, 0.85)
    n = int(SR * 0.55)
    save('sfx_hurt', lowpass(noise(0.55), 900) * env(n, 0.002, 0.14) * 2 + sweep(330, 70, 0.55, 0.5) * env(n, 0.002, 0.16) * 1.1
         + highpass(noise(0.55), 2200) * env(n, 0.001, 0.04) * 0.4, 0.95)
    save('sfx_reflect', mix(0.4, [(0, slash(0.16, 700, 1500, 6000)), (0.02, glock(86, 0.36, 0.8)), (0.05, glock(93, 0.33, 0.6))]), 0.85)
    n = int(SR * 0.4)
    crack = mix(0.4, [(at, highpass(noise(0.05), 1200) * env(int(SR * 0.05), 0.001, 0.012) * v)
                      for at, v in ((0, 1.0), (0.025, 0.8), (0.06, 0.6), (0.1, 0.45), (0.17, 0.3))])
    save('sfx_smash', crack + lowpass(noise(0.4), 700) * env(n, 0.002, 0.09) * 1.6, 0.9)
    save('sfx_mount', mix(0.75, [(0.0, marimba(74, 0.35)), (0.09, marimba(78, 0.35)), (0.18, marimba(81, 0.35)),
                                 (0.27, marimba(86, 0.45))]), 0.75)
    save('sfx_dismount', mix(0.5, [(0.0, marimba(81, 0.25)), (0.1, marimba(76, 0.3)), (0.2, marimba(69, 0.3))]), 0.7)
    n = int(SR * 1.1)
    rise = highpass(noise(1.1), 600)
    rise = lowpass(rise, 4200) * np.linspace(0, 1, n) ** 0.5 * env(n, 0.02, 0.6)
    save('sfx_boost', rise + sweep(200, 1200, 1.1, 0.6) * env(n, 0.05, 0.35) * 0.35
         + mix(1.1, [(0.05 + i * 0.07, glock(n_, 0.6, 0.35)) for i, n_ in enumerate((74, 81, 86, 90, 93))]), 0.9)
    n = int(SR * 0.8)
    save('sfx_quake', sweep(110, 30, 0.8, 0.4) * env(n, 0.003, 0.25) * 1.4 + lowpass(noise(0.8), 500) * env(n, 0.004, 0.22) * 2, 0.95)
    over = mix(1.7, [(0.0, marimba(74, 0.6)), (0.22, marimba(71, 0.6)), (0.44, marimba(67, 0.7)), (0.68, marimba(62, 1.0))])
    n = len(over)
    save('sfx_over', over * 0.8 + lowpass(noise(1.7), 380) * env(n, 0.05, 0.4) * 2.4, 0.9)
    n = int(SR * 0.6)
    save('sfx_shield', mix(0.6, [(0, glock(93, 0.5, 0.8)), (0.02, glock(98, 0.5, 0.5))])
         + highpass(noise(0.6), 3000) * env(n, 0.001, 0.1) * 0.5, 0.8)
    save('sfx_power', mix(0.6, [(i * 0.05, glock(n_, 0.4, 0.6)) for i, n_ in enumerate((79, 83, 86, 91))]), 0.7)
    save('sfx_mission', mix(1.1, [(0.0, glock(81, 0.5)), (0.14, glock(86, 0.5)), (0.28, glock(90, 0.5)),
                                  (0.42, glock(93, 0.65)), (0.42, glock(86, 0.65, 0.5))]), 0.75)
    n = int(SR * 0.3)
    save('sfx_grind', highpass(noise(0.3), 2500) * env(n, 0.005, 0.12) + glock(96, 0.3, 0.5), 0.6)
    save('sfx_warn', mix(0.42, [(0, glock(88, 0.16, 0.8)), (0.12, glock(88, 0.16, 0.8)), (0.24, glock(88, 0.16, 0.8))]), 0.7)
    n = int(SR * 0.11)
    save('sfx_step', lowpass(highpass(noise(0.11), 500), 2600) * env(n, 0.003, 0.028) + sweep(150, 90, 0.11) * env(n, 0.002, 0.02) * 0.4, 0.7)
    n = int(SR * 0.2)
    save('sfx_dodge', highpass(noise(0.2), 2600) * np.sin(np.pi * np.linspace(0, 1, n)) ** 2 * 0.7 + glock(98, 0.2, 0.25), 0.6)
    n = int(SR * 0.07)
    save('sfx_click', sweep(900, 700, 0.07) * env(n, 0.002, 0.018), 0.55)


def loops():
    def seamless(x, fade=0.25):
        f = int(SR * fade)
        head, tail = x[:f].copy(), x[-f:].copy()
        k = np.linspace(0, 1, f)
        x = x[:-f].copy()
        x[:f] = head * np.sqrt(k) + tail * np.sqrt(1 - k)
        return x

    n = noise(2.25)
    ski = highpass(lowpass(n, 3200), 900)
    ski *= 0.85 + 0.15 * lowpass(noise(2.25), 14) * 8
    save('loop_ski', seamless(ski), 0.55)


if __name__ == '__main__':
    os.makedirs(OUT, exist_ok=True)
    for f in os.listdir(OUT):
        if f.startswith(('sfx_', 'loop_')):
            os.remove(os.path.join(OUT, f))
    music()
    sfx()
    loops()
    for f in sorted(os.listdir(OUT)):
        print(f, os.path.getsize(os.path.join(OUT, f)))
