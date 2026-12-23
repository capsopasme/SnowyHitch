#!/usr/bin/env python3
"""生成 app/src/main/assets/art/ 下的贴图和 game/ArtTable.java。

用法:
  python3 tools/art/make_art.py                  只重画涂鸦素材（主角沿用现有贴图）
  python3 tools/art/make_art.py --hero <目录>    连主角一起重做，目录里放四张原图

依赖: numpy, opencv-python, skia-python
"""
import argparse
import json
import os
import sys

import cv2
import numpy as np
import skia

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))
sys.path.insert(0, HERE)

import doodle  # noqa: E402
from matte import matte, split  # noqa: E402

ART = os.path.join(ROOT, 'app/src/main/assets/art')
TABLE = os.path.join(ROOT, 'app/src/main/java/io/github/capsopasme/snowyhitch/game/ArtTable.java')
HERO_BOXES = os.path.join(HERE, 'hero_boxes.json')

SHEETS = {
    'A': ('紫黑幽影骑士翻转动作帧.png', 2, 4),
    'B': ('幽影骑士坠落与重生九格图.png', 3, 3),
    'C': ('幽影骑士旋转动作分镜.png', 2, 4),
    'P': ('紫雾中的虚空暗影领主.png', 1, 1),
}

UNIT = 0.29          # 原图 1 像素 = 多少设计单位
AIR_Y = -46          # 空中姿势：躯干中心离脚底原点的高度

# 名称: (帧, 躯干中心 x, 锚点 y, 类型)。air 用躯干中心对齐 AIR_Y；ground 用着地点对齐原点
POSES = {
    'h_idle': ('A0', 262, 205, 'air'),
    'h_glide': ('B1', 248, 176, 'air'),
    'h_jump': ('A2', 236, 180, 'air'),
    'h_apex': ('A3', 250, 188, 'air'),
    'h_fall': ('B2', 256, 182, 'air'),
    'h_tuck': ('C5', 214, 216, 'air'),
    'h_leap': ('B8', 250, 200, 'air'),
    'h_land': ('B3', 252, 298, 'ground'),
    'h_down': ('B4', 262, 268, 'ground'),
    'h_crawl': ('B6', 240, 268, 'ground'),
    'h_rise': ('B7', 232, 322, 'ground'),
}
TITLE = ('h_title', 'P0', 930, 1000, 0.15, 0.5)  # 名称, 帧, 中心 x, 底 y, 单位/像素, 存图缩放


def save(img_bgra, name):
    cv2.imwrite(os.path.join(ART, name + '.webp'), img_bgra, [cv2.IMWRITE_WEBP_QUALITY, 92])


def glow_of(rgba):
    """剪影膨胀模糊后的紫色光晕（低分辨率，夜里衬出深色角色）。返回贴图和四周扩出的原图像素数。"""
    pad = 36
    a = cv2.copyMakeBorder(rgba[..., 3], pad, pad, pad, pad, cv2.BORDER_CONSTANT, value=0)
    small = cv2.resize(a, None, fx=0.25, fy=0.25, interpolation=cv2.INTER_AREA)
    small = cv2.dilate(small, cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (5, 5)))
    small = cv2.GaussianBlur(small, (0, 0), 3.2)
    out = np.zeros(small.shape + (4,), np.uint8)
    out[..., :3] = 255      # 白色，游戏里着色
    out[..., 3] = small
    return out, pad


def hero(src):
    os.makedirs(ART, exist_ok=True)
    frames = {}
    for key, (name, rows, cols) in SHEETS.items():
        for i, f in enumerate(split(matte(os.path.join(src, name)), rows, cols)):
            frames[key + str(i)] = f
    boxes = {}

    def put(name, img, cx, cy, unit, base_y):
        h, w = img.shape[:2]
        boxes[name] = [-cx * unit, base_y - cy * unit, w * unit, h * unit]
        glow, pad = glow_of(img)
        gh, gw = glow.shape[:2]
        boxes[name + '_g'] = [-(cx + pad) * unit, base_y - (cy + pad) * unit, gw * 4 * unit, gh * 4 * unit]
        save(glow, name + '_g')

    for name, (key, cx, cy, kind) in POSES.items():
        img = frames[key]
        put(name, img, cx, cy, UNIT, AIR_Y if kind == 'air' else 3)
        save(img, name)
    name, key, cx, cy, unit, scale = TITLE
    img = frames[key]
    put(name, img, cx, cy, unit, -2)
    save(cv2.resize(img, None, fx=scale, fy=scale, interpolation=cv2.INTER_AREA), name)
    with open(HERO_BOXES, 'w') as f:
        json.dump(boxes, f, indent=1)


def doodles():
    os.makedirs(ART, exist_ok=True)
    boxes = {}
    for name, (box, draw, px) in doodle.sprites().items():
        img, b = doodle.render(box, draw, px)
        arr = img.toarray(colorType=skia.kBGRA_8888_ColorType, alphaType=skia.kUnpremul_AlphaType)
        save(np.ascontiguousarray(arr), name)
        boxes[name] = list(b)
    return boxes


def write_table(boxes):
    names = sorted(boxes)
    lines = ['package io.github.capsopasme.snowyhitch.game;', '',
             '/** 由 tools/art/make_art.py 生成，不要手改。每项是贴图相对锚点的 左、上、宽、高（设计单位）。 */',
             'final class ArtTable {', '    private ArtTable() {}', '',
             '    static final String[] NAMES = {']
    for i in range(0, len(names), 8):
        lines.append('            ' + ', '.join('"%s"' % n for n in names[i:i + 8]) + ',')
    lines += ['    };', '', '    static final float[] BOX = {']
    for n in names:
        lines.append('            %s, // %s' % (', '.join('%.2ff' % v for v in boxes[n]), n))
    lines += ['    };', '}', '']
    with open(TABLE, 'w') as f:
        f.write('\n'.join(lines))


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--hero', help='四张主角原图所在目录')
    args = ap.parse_args()
    if args.hero:
        hero(args.hero)
    boxes = doodles()
    with open(HERO_BOXES) as f:
        boxes.update(json.load(f))
    write_table(boxes)
    total = sum(os.path.getsize(os.path.join(ART, n)) for n in os.listdir(ART))
    print('%d 张贴图, %.0f KB' % (len(os.listdir(ART)), total / 1024))


if __name__ == '__main__':
    main()
