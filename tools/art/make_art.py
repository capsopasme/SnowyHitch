#!/usr/bin/env python3
"""生成 app/src/main/assets/art/ 下的贴图、game/ArtTable.java 和桌面图标。

用法: python3 tools/art/make_art.py      依赖: numpy, opencv-python, skia-python
"""
import os
import sys

import cv2
import numpy as np
import skia

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))
sys.path.insert(0, HERE)

import doodle  # noqa: E402
import hero_parts  # noqa: E402

ART = os.path.join(ROOT, 'app/src/main/assets/art')
ICON = os.path.join(ROOT, 'app/src/main/res/drawable-nodpi/ic_fg.webp')
TABLE = os.path.join(ROOT, 'app/src/main/java/io/github/capsopasme/snowyhitch/game/ArtTable.java')


def save(img_bgra, name):
    cv2.imwrite(os.path.join(ART, name + '.webp'), img_bgra, [cv2.IMWRITE_WEBP_QUALITY, 92])


def doodles():
    boxes = {}
    for name, (box, draw, px) in doodle.sprites().items():
        img, b = doodle.render(box, draw, px)
        arr = img.toarray(colorType=skia.kBGRA_8888_ColorType, alphaType=skia.kUnpremul_AlphaType)
        save(np.ascontiguousarray(arr), name)
        boxes[name] = list(b)
    return boxes


def icon():
    """桌面图标前景：立绘的头盔和披风，铺满到边，圆形、方形遮罩都不会切到脸"""
    art = hero_parts.load('title').astype(np.float32)
    art[..., :3] *= art[..., 3:] / 255
    size, scale, cx, cy = 432, 1.42, 466, 92
    m = np.float32([[scale, 0, size / 2 - cx * scale], [0, scale, size / 2 - cy * scale]])
    out = cv2.warpAffine(art, m, (size, size), flags=cv2.INTER_CUBIC, borderValue=(0, 0, 0, 0))
    a = np.clip(out[..., 3:], 0, 255)
    out = np.dstack([np.clip(out[..., :3] / np.maximum(a, 1) * 255, 0, 255), a]).round().astype(np.uint8)
    os.makedirs(os.path.dirname(ICON), exist_ok=True)
    cv2.imwrite(ICON, out, [cv2.IMWRITE_WEBP_QUALITY, 92])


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
    os.makedirs(ART, exist_ok=True)
    for f in os.listdir(ART):
        os.remove(os.path.join(ART, f))
    boxes = doodles()
    for name, (img, box) in hero_parts.build().items():
        save(img, name)
        boxes[name] = box
    write_table(boxes)
    icon()
    total = sum(os.path.getsize(os.path.join(ART, n)) for n in os.listdir(ART))
    print('%d 张贴图, %.0f KB' % (len(os.listdir(ART)), total / 1024))


if __name__ == '__main__':
    main()
