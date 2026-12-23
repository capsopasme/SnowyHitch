"""白底角色图抠图与切帧。

附件是“深紫角色 + 半透明紫雾 + 纯白底”，按 color-to-alpha 处理：
离白越远越不透明，再把合成进去的白色减掉；轮廓内部的亮部（眼睛、描边高光）补成实心。
"""
import cv2
import numpy as np


def matte(path):
    """返回 BGRA（未预乘）。"""
    img = cv2.imread(path, cv2.IMREAD_COLOR)
    if img is None:
        raise SystemExit("读不到图片: " + path)
    f = img.astype(np.float32)
    d = 255.0 - f.min(axis=2)
    a = np.clip((d - 7.0) / 175.0, 0.0, 1.0)

    # 轮廓内部补实：高不透明区域闭运算后取外轮廓填充
    core = (a > 0.6).astype(np.uint8)
    core = cv2.morphologyEx(core, cv2.MORPH_CLOSE, cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (5, 5)))
    contours, _ = cv2.findContours(core, cv2.RETR_EXTERNAL, cv2.CHAIN_APPROX_SIMPLE)
    inside = np.zeros_like(core)
    cv2.drawContours(inside, contours, -1, 1, thickness=cv2.FILLED)
    inside = cv2.erode(inside, cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (7, 7)))
    a = np.where((inside > 0) & (d > 105), 1.0, a)
    safe = np.maximum(a, 1e-3)[..., None]
    fg = np.clip((f - (1.0 - a[..., None]) * 255.0) / safe, 0, 255)
    fg[a <= 0] = 0
    out = np.dstack([fg, a * 255.0]).round().astype(np.uint8)
    return out


def split(rgba, rows, cols):
    """按网格归属连通块切帧，返回 rows*cols 个裁剪好的 BGRA。"""
    mask = (rgba[..., 3] > 10).astype(np.uint8)
    n, lab, stat, cen = cv2.connectedComponentsWithStats(mask, 8)
    h, w = mask.shape
    groups = [[] for _ in range(rows * cols)]
    for i in range(1, n):
        if stat[i, cv2.CC_STAT_AREA] < 12:
            continue
        cx, cy = cen[i]
        c = min(cols - 1, int(cx * cols / w))
        r = min(rows - 1, int(cy * rows / h))
        groups[r * cols + c].append(i)
    frames = []
    for ids in groups:
        keep = np.isin(lab, ids)
        ys, xs = np.nonzero(keep)
        x0, x1, y0, y1 = xs.min(), xs.max() + 1, ys.min(), ys.max() + 1
        crop = rgba[y0:y1, x0:x1].copy()
        crop[~keep[y0:y1, x0:x1]] = 0
        frames.append(crop)
    return frames
