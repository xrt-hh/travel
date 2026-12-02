#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
由 model.py 直接渲染 ER 图 PNG（纯本地，零外部依赖，仅需 Pillow）。

修正说明：
  - 画布按 SCALE 倍超采样，所有坐标与字号同步放大后再绘制，避免内容只占左上角
  - 总体图按功能域分区块布局，域内表相邻，显著减少连线交叉
  - 分域图含完整属性，域外表以紧凑引用框呈现
"""
import os
from collections import OrderedDict

from PIL import Image, ImageDraw, ImageFont

from model import T, RELATIONS, DOMAINS

FONT_R = r"C:\Windows\Fonts\msyh.ttc"
FONT_B = r"C:\Windows\Fonts\msyhbd.ttc"

HEAD_FILL = "#dae8fc"
HEAD_STROKE = "#6c8ebf"
HEAD_TEXT = "#1F3864"
BODY_FILL = "#ffffff"
BODY_TEXT = "#333333"
DESC_TEXT = "#8a8a8a"
REL_LINE = "#b6c2ce"
REL_TEXT = "#55606b"
GROUP_FILL = "#fafbfc"
GROUP_STROKE = "#d5dde5"
GROUP_TEXT = "#1F3864"

TBL_W = 330
HEAD_H = 32
ROW_H = 28
COL_GAP = 140
ROW_GAP = 46
PAD = 9
SCALE = 2

_fcache = {}


def f(size, bold=False):
    key = (size, bold)
    if key not in _fcache:
        _fcache[key] = ImageFont.truetype(FONT_B if bold else FONT_R, int(size * SCALE))
    return _fcache[key]


def S(v):
    """逻辑坐标 → 物理坐标"""
    return v * SCALE


def text_w(d, s, font):
    return d.textlength(s, font=font) / SCALE


def wrap(d, text, font, maxw):
    lines, cur = [], ""
    for ch in text:
        if text_w(d, cur + ch, font) > maxw and cur:
            lines.append(cur)
            cur = ch
        else:
            cur += ch
    if cur:
        lines.append(cur)
    return lines


def table_h(tbl, with_attrs):
    if not with_attrs:
        return HEAD_H + 24
    h = HEAD_H + 4
    for c in T[tbl]["cols"]:
        h += 14
        if c[5]:
            h += 12
        h += ROW_H - 14
    return h + 4


def draw_table(d, x, y, tbl, with_attrs):
    meta = T[tbl]
    h = table_h(tbl, with_attrs)
    X, Y, W, H = S(x), S(y), S(TBL_W), S(h)
    d.rounded_rectangle([X, Y, X + W, Y + H], radius=5 * SCALE,
                        fill=BODY_FILL, outline=HEAD_STROKE, width=SCALE)
    d.rounded_rectangle([X, Y, X + W, Y + S(HEAD_H)], radius=5 * SCALE,
                        fill=HEAD_FILL, outline=HEAD_STROKE, width=SCALE)
    d.rectangle([X, Y + S(HEAD_H) - 5 * SCALE, X + W, Y + S(HEAD_H)], fill=HEAD_FILL)
    f15, f11 = f(14, True), f(10)
    tw = text_w(d, tbl, f15)
    d.text((X + (W - tw * SCALE) / 2, Y + S(6)), tbl, font=f15, fill=HEAD_TEXT)
    tw2 = text_w(d, meta["cn"], f11)
    d.text((X + (W - tw2 * SCALE) / 2, Y + S(HEAD_H) + S(1)), meta["cn"], font=f11, fill="#6b7a88")

    if not with_attrs:
        return h

    yy = y + HEAD_H + 4
    for c in meta["cols"]:
        name, typ, key, null, dflt, desc = c
        tag = {"PK": " PK", "FK": " FK", "UK": " UK"}.get(key, "")
        nm = " NULL" if null == "Y" else ""
        d.text((S(x + PAD), S(yy)), f"{name} : {typ}{nm}{tag}", font=f11, fill=BODY_TEXT)
        yy += 14
        if desc:
            f10 = f(9)
            for ln in wrap(d, desc, f10, TBL_W - 2 * PAD):
                d.text((S(x + PAD), S(yy)), ln, font=f10, fill=DESC_TEXT)
                yy += 12
        yy += ROW_H - 14
    return h


def crow(d, x, y, kind):
    X, Y = S(x), S(y)
    if kind == "one":
        d.line([(X, Y - S(8)), (X, Y + S(8))], fill=REL_TEXT, width=2 * SCALE)
    elif kind == "many":
        for dx, dy in ((-7, -9), (0, -9), (-7, 9), (0, 9)):
            d.line([(X, Y), (X + S(dx), Y + S(dy))], fill=REL_TEXT, width=2 * SCALE)


def draw_rel(d, p1, p2, label, card):
    x1, y1 = p1
    x2, y2 = p2
    sdir, ddir = card.split(":")
    f11 = f(10)
    if abs(y1 - y2) < 2:
        d.line([(S(x1), S(y1)), (S(x2), S(y2))], fill=REL_LINE, width=2 * SCALE)
        lx, ly = (x1 + x2) / 2, y1 - 13
    else:
        mx = (x1 + x2) / 2
        d.line([(S(x1), S(y1)), (S(mx), S(y1)), (S(mx), S(y2)), (S(x2), S(y2))],
               fill=REL_LINE, width=2 * SCALE)
        lx, ly = mx, (y1 + y2) / 2 - 13
    crow(d, x1, y1, sdir)
    crow(d, x2, y2, ddir)
    tw = text_w(d, label, f11)
    d.rectangle([S(lx - tw / 2 - 4), S(ly - 10), S(lx + tw / 2 + 4), S(ly + 9)],
                fill="#ffffff")
    d.text((S(lx - tw / 2), S(ly - 9)), label, font=f11, fill=REL_TEXT)


def canvas(W, H):
    img = Image.new("RGB", (int(S(W)), int(S(H))), "#ffffff")
    return img, ImageDraw.Draw(img)


def finish(img, W, H):
    return img.resize((int(W), int(H)), Image.LANCZOS)


# ------------------------------------------------------------------ 总体图
def render_overview():
    """按功能域分区块布局，域内表相邻以减少连线交叉。
    块内表用多列网格，块之间按 2+1 两行排布，使整图长宽比适合论文页面。"""
    def block_cols(n):
        if n <= 3:
            return 1
        if n <= 8:
            return 2
        return 3

    # 每个域：块内表网格
    blocks = []
    for dname, tables in DOMAINS.items():
        cols = block_cols(len(tables))
        rows = (len(tables) + cols - 1) // cols
        pos = {}
        for i, tbl in enumerate(tables):
            c = i % cols
            r = i // cols
            x = c * (TBL_W + COL_GAP)
            y = r * (HEAD_H + 24 + ROW_GAP)
            pos[tbl] = (x, y, HEAD_H + 24)
        bw = cols * TBL_W + (cols - 1) * COL_GAP
        bh = rows * (HEAD_H + 24 + ROW_GAP)
        blocks.append({"name": dname, "tables": tables, "pos": pos,
                       "w": bw, "h": bh, "cols": cols})

    # 块排布：每行最多 2 块
    BLOCK_GAP = 80
    ROW_GAP_BLOCK = 60
    placed = []
    bx = 30
    row_y = 0
    row_max_h = 0
    row_idx = 0
    for b in blocks:
        if row_idx == 2:
            placed.append((bx, row_y, b))
            row_y += row_max_h + ROW_GAP_BLOCK
            bx = 30
            row_max_h = 0
            row_idx = 0
        placed.append((bx, row_y, b))
        bx += b["w"] + BLOCK_GAP
        row_max_h = max(row_max_h, b["h"])
        row_idx += 1
        if row_idx == 2:
            row_y += row_max_h + ROW_GAP_BLOCK
            bx = 30
            row_max_h = 0
            row_idx = 0
    if row_idx > 0:
        row_y += row_max_h + ROW_GAP_BLOCK

    total_w = max(px + b["w"] for px, py, b in placed)
    W = total_w + 30
    H = row_y + 40

    img, d = canvas(W, H)
    d.text((S(30), S(24)), "总体 E-R 图（24 张表）", font=f(19, True), fill=HEAD_TEXT)
    d.text((S(30), S(52)),
           "任务书列定核心表 17 张，本设计另加支撑表 7 张。按功能域分区，域内表相邻以减少连线交叉；分域图含完整字段属性。",
           font=f(11), fill="#6b7a88")

    # 域块背景
    for px, py, b in placed:
        d.rounded_rectangle([S(px - 16), S(py + 62), S(px + b["w"] + 10), S(py + 62 + b["h"] + 6)],
                            radius=8 * SCALE, fill=GROUP_FILL, outline=GROUP_STROKE, width=SCALE)
        d.text((S(px - 6), S(py + 66)), b["name"], font=f(13, True), fill=GROUP_TEXT)

    # 全局位置
    gpos = {}
    for px, py, b in placed:
        for tbl, (lx, ly, lh) in b["pos"].items():
            gpos[tbl] = (px + lx, py + 90 + ly, lh)

    # 关系线
    for s, t, card, lab, sf, df in RELATIONS:
        if s not in gpos or t not in gpos:
            continue
        x1, y1, h1 = gpos[s]
        x2, y2, h2 = gpos[t]
        draw_rel(d, (x1 + TBL_W / 2, y1 + h1), (x2 + TBL_W / 2, y2), lab, card)

    # 实体
    for tbl, (x, y, h) in gpos.items():
        draw_table(d, x, y, tbl, False)
    return finish(img, W, H)


# ------------------------------------------------------------------ 分域图
def render_domain(dname, tables):
    tset = set(tables)
    external = OrderedDict()
    for s, t, card, lab, sf, df in RELATIONS:
        if s in tset and t not in tset:
            external.setdefault(t, []).append((s, lab, card))
        elif t in tset and s not in tset:
            external.setdefault(s, []).append((t, lab, card))

    col_x = [40, 40 + TBL_W + COL_GAP, 40 + 2 * (TBL_W + COL_GAP)]
    col_h = [0, 0, 0]
    pos = {}
    for i, tbl in enumerate(tables):
        c = i % 3
        x = col_x[c]
        y = 96 + col_h[c]
        h = table_h(tbl, True)
        pos[tbl] = (x, y, h)
        col_h[c] += h + ROW_GAP

    # 域外表引用框（右侧一列）
    ext_x = 40 + 3 * (TBL_W + COL_GAP) + 30
    ext_y = 96
    ext_pos = {}
    for tbl, links in external.items():
        ext_pos[tbl] = (ext_x, ext_y)
        ext_y += 118

    W = max(ext_x + 250, max(col_x[c] + TBL_W for c in range(3))) + 40
    H = max(96 + max(col_h), ext_y) + 40

    img, d = canvas(W, H)
    d.text((S(40), S(24)), f"{dname} E-R 图（含完整属性）", font=f(19, True), fill=HEAD_TEXT)
    d.text((S(40), S(52)),
           "字段格式：列名 : 类型 [PK/FK/UK]；FK 行末尾为外键目标说明。右侧虚线框为域外表引用。",
           font=f(11), fill="#6b7a88")

    # 关系（域内）
    for s, t, card, lab, sf, df in RELATIONS:
        if s in pos and t in pos:
            x1, y1, h1 = pos[s]
            x2, y2, h2 = pos[t]
            draw_rel(d, (x1 + TBL_W / 2, y1 + h1), (x2 + TBL_W / 2, y2), lab, card)

    # 域内实体
    for tbl, (x, y, h) in pos.items():
        draw_table(d, x, y, tbl, True)

    # 域外表引用框
    for tbl, links in external.items():
        x, y = ext_pos[tbl]
        meta = T[tbl]
        f11, f10 = f(10), f(9)
        lines = [f"{tbl}（{meta['cn']}）", ""]
        for _, lab, card in links:
            lines.append(f"· {lab}（{card}）")
        txt = "\n".join(lines)
        bbox = [S(x), S(y), S(x + 240), S(y + 22 + 13 * len(lines))]
        d.rounded_rectangle(bbox, radius=5 * SCALE, fill="#f7f8fa",
                            outline="#b9c2cc", width=SCALE)
        yy = y + 7
        for i, ln in enumerate(lines):
            d.text((S(x + 9), S(yy)), ln, font=(f11 if i == 0 else f10),
                   fill=(HEAD_TEXT if i == 0 else REL_TEXT))
            yy += 13
    return finish(img, W, H)


def main():
    os.chdir(os.path.dirname(os.path.abspath(__file__)))
    img = render_overview()
    img.save("ER图-01-总体.png", dpi=(200, 200))
    print("已生成 ER图-01-总体.png", img.size)
    for i, (dname, tables) in enumerate(DOMAINS.items(), start=2):
        img = render_domain(dname, tables)
        fn = f"ER图-0{i}-{dname}.png"
        img.save(fn, dpi=(200, 200))
        print(f"已生成 {fn}", img.size)


if __name__ == "__main__":
    main()
