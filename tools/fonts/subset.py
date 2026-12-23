#!/usr/bin/env python3
"""把系统里的思源宋体（Noto Serif CJK SC，OFL 授权）裁成只含游戏用字的小字库。

游戏里的文字改动后重跑一次： python3 tools/fonts/subset.py   （需要 pip install fonttools）
漏掉的字手机会用系统字体顶上，不会显示成方块。
"""
import pathlib
import re
import string

from fontTools import subset
from fontTools.ttLib import TTCollection

ROOT = pathlib.Path(__file__).resolve().parents[2]
SRC = ROOT / "app/src/main/java"
OUT = ROOT / "app/src/main/assets/fonts"
NOTO = pathlib.Path("/usr/share/fonts/opentype/noto")


def used_chars():
    chars = set(string.ascii_letters + string.digits + string.punctuation + " ·×　…！？，。：；（）《》“”、—")
    for path in SRC.rglob("*.java"):
        code = re.sub(r"/\*.*?\*/", "", path.read_text(encoding="utf-8"), flags=re.S)
        for line in code.splitlines():
            for literal in re.findall(r'"((?:[^"\\\n]|\\.)*)"', line):
                chars.update(c for c in literal if ord(c) > 0x7F)
    return "".join(sorted(chars))


def sc_face(path):
    for face in TTCollection(str(path)).fonts:
        if face["name"].getDebugName(1).endswith("SC"):
            return face
    raise SystemExit("没找到简体字面: %s" % path)


def build(weight, out, chars):
    font = sc_face(NOTO / ("NotoSerifCJK-%s.ttc" % weight))
    options = subset.Options()
    options.name_IDs = [0, 1, 2, 3, 4, 5, 6, 13, 14]  # 保留版权与授权说明
    options.layout_features = ["kern", "palt", "vert"]
    options.notdef_outline = True
    s = subset.Subsetter(options)
    s.populate(text=chars)
    s.subset(font)
    font.save(str(out))
    print(out.name, len(chars), "字", out.stat().st_size // 1024, "KB")


if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    text = used_chars()
    build("Regular", OUT / "serif-regular.otf", text)
    build("Bold", OUT / "serif-bold.otf", text)
