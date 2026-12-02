#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
由 model.py 直接渲染 ER 图 SVG（不依赖 draw.io）。
与 .drawio 同源同数据，图形风格保持一致（蓝色实体框 + crow's foot 关系）。
"""
import html
import os
from collections import OrderedDict
from model import T, RELATIONS, DOMAINS

W = 2400
FONT = "Microsoft YaHei"
HEAD_FILL = "#dae8fc"
HEAD_STROKE = "#6c8ebf"
HEAD_TEXT = "#1F3864"
ATTR_FILL = "#ffffff"
ATTR_TEXT = "#333333"
REL_COLOR = "#4d4d4d"
LINE_COLOR = "#b3b3b3"

ROW_H = 26
HEAD_H = 30
TBL_W = 300
COL_GAP = 130
ROW_GAP = 46


def esc(s):
    return html.escape(str(s))


def wrap_cn(text, per_line):
    """按字符数折行（中文等宽近似）"""
    out, line, n = [], "", 0
    for ch in text:
        w = 2 if ord(ch) > 0x2E80 else 1
        if n + w > per_line:
            out.append(line)
            line, n = "", 0
        line += ch
        n += w
    if line:
        out.append(line)
    return out


def table_box(x, y, tbl, with_attrs=True):
    """返回 (svg片段, 高度)"""
    meta = T[tbl]
    cols = meta["cols"]
    if with_attrs:
        body_lines = []
        for c in cols:
            name, typ, key, null, dflt, desc = c
            tag = {"PK": " PK", "FK": " FK", "UK": " UK"}.get(key, "")
            nm = " NULL" if null == "Y" else ""
            line1 = f"{name} : {typ}{nm}{tag}"
            body_lines.append((line1, desc))
        h = HEAD_H + len(body_lines) * ROW_H + 6
    else:
        body_lines = []
        h = HEAD_H + 6

    s = []
    s.append(f'<rect x="{x}" y="{y}" width="{TBL_W}" height="{h}" rx="4" '
             f'fill="{ATTR_FILL}" stroke="{HEAD_STROKE}" stroke-width="1"/>')
    s.append(f'<rect x="{x}" y="{y}" width="{TBL_W}" height="{HEAD_H}" rx="4" '
             f'fill="{HEAD_FILL}" stroke="{HEAD_STROKE}" stroke-width="1"/>')
    s.append(f'<text x="{x + TBL_W/2}" y="{y + HEAD_H/2}" text-anchor="middle" '
             f'dominant-baseline="central" font-family="{FONT}" font-size="15" '
             f'font-weight="500" fill="{HEAD_TEXT}">{esc(tbl)}</text>')
    s.append(f'<text x="{x + TBL_W/2}" y="{y + HEAD_H + 1}" text-anchor="middle" '
             f'dominant-baseline="central" font-family="{FONT}" font-size="11" '
             f'fill="#666666">{esc(meta["cn"])}</text>')

    if with_attrs:
        yy = y + HEAD_H + 12
        for line1, desc in body_lines:
            s.append(f'<text x="{x + 8}" y="{yy}" font-family="{FONT}" font-size="11" '
                     f'fill="{ATTR_TEXT}">{esc(line1)}</text>')
            yy += 13
            if desc:
                s.append(f'<text x="{x + 8}" y="{yy}" font-family="{FONT}" font-size="10" '
                         f'fill="#8a8a8a">{esc(desc)}</text>')
                yy += 3
            yy += ROW_H - 16
    return "\n".join(s), h


def crow_foot(x, y, direction):
    """crow's foot 符号。direction: 'many' | 'one' | 'zero_many'"""
    if direction == "one":
        return (f'<path d="M {x} {y-7} L {x} {y+7}" stroke="{REL_COLOR}" '
                f'stroke-width="1.4" fill="none"/>')
    if direction == "many":
        return (f'<path d="M {x} {y} L {x-6} {y-8} M {x} {y} L {x} {y-8} '
                f'M {x} {y} L {x-6} {y+8} M {x} {y} L {x} {y+8}" '
                f'stroke="{REL_COLOR}" stroke-width="1.4" fill="none"/>')
    return ""


def rel_line(x1, y1, x2, y2, label, card):
    """正交折线 + 端点符号 + 标签"""
    s = []
    mx = (x1 + x2) / 2
    if abs(y1 - y2) < 1:
        pts = f"M {x1} {y1} L {x2} {y2}"
    else:
        pts = f"M {x1} {y1} L {mx} {y1} L {mx} {y2} L {x2} {y2}"
    s.append(f'<path d="{pts}" stroke="{LINE_COLOR}" stroke-width="1.3" fill="none"/>')
    # 端点符号
    src_dir = card.split(":")[0]
    dst_dir = card.split(":")[1]
    if abs(y1 - y2) < 1:
        s.append(crow_foot(x1, y1, src_dir))
        s.append(crow_foot(x2, y2, dst_dir))
    else:
        s.append(crow_foot(x1, y1, src_dir))
        s.append(crow_foot(x2, y2, dst_dir))
    # 标签
    lx, ly = mx, (y1 + y2) / 2 - 8 if abs(y1 - y2) > 1 else y1 - 10
    s.append(f'<rect x="{lx-4}" y="{ly-9}" width="{len(label)*11+10}" height="17" '
             f'fill="#ffffff" opacity="0.92" rx="2"/>')
    s.append(f'<text x="{lx}" y="{ly}" text-anchor="middle" dominant-baseline="central" '
             f'font-family="{FONT}" font-size="11" fill="{REL_COLOR}">{esc(label)}</text>')
    return "\n".join(s)


def render_page(title, tables, with_attrs=True, note=""):
    """渲染一页，返回 (svg, width, height)"""
    # 布局：三列流式
    col_x = [40, 40 + TBL_W + COL_GAP, 40 + 2 * (TBL_W + COL_GAP)]
    col_h = [0, 0, 0]
    pos = {}
    for i, tbl in enumerate(tables):
        c = i % 3
        x = col_x[c]
        y = 70 + col_h[c]
        meta = T[tbl]
        h = (HEAD_H + len(meta["cols"]) * ROW_H + 6) if with_attrs else (HEAD_H + 6)
        pos[tbl] = (x, y, h)
        col_h[c] += h + ROW_GAP

    maxw = max(col_x[c] + TBL_W for c in range(3))
    maxh = 70 + max(col_h) + 40

    body = []
    body.append(f'<text x="40" y="34" font-family="{FONT}" font-size="20" '
                f'font-weight="500" fill="{HEAD_TEXT}">{esc(title)}</text>')
    if note:
        body.append(f'<text x="40" y="54" font-family="{FONT}" font-size="12" '
                    f'fill="#666666">{esc(note)}</text>')

    # 先画关系（在实体下方）
    for s, d, card, lab, sf, df in RELATIONS:
        if s not in pos or d not in pos:
            continue
        x1, y1, h1 = pos[s]
        x2, y2, h2 = pos[d]
        body.append(rel_line(x1 + TBL_W / 2, y1 + h1, x2 + TBL_W / 2, y2, lab, card))

    # 再画实体
    for tbl, (x, y, h) in pos.items():
        frag, _ = table_box(x, y, tbl, with_attrs)
        body.append(frag)

    return "\n".join(body), maxw, maxh


def svg_page(title, tables, with_attrs, note=""):
    inner, w, h = render_page(title, tables, with_attrs, note)
    return (f'<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{h}" '
            f'viewBox="0 0 {w} {h}">\n'
            f'<rect width="{w}" height="{h}" fill="#ffffff"/>\n'
            f'{inner}\n</svg>')


def main():
    out_dir = os.path.dirname(os.path.abspath(__file__))
    os.chdir(out_dir)

    # 1) 总体图：全部表，仅表名
    alltbl = list(T.keys())
    svg = svg_page("总体 E-R 图（24 张表）", alltbl, False,
                   "任务书列定核心表 17 张，本设计另加支撑表 7 张；分域图见后续三页（含完整属性）")
    open("ER图-01-总体.svg", "w", encoding="utf-8").write(svg)
    print("已生成 ER图-01-总体.svg")

    # 2) 分域图
    for i, (dname, tables) in enumerate(DOMAINS.items(), start=2):
        svg = svg_page(f"{dname} E-R 图（含完整属性）", tables, True,
                       "字段格式：列名 : 类型 [PK/FK/UK]；FK 行末尾为外键目标说明")
        fn = f"ER图-0{i}-{dname}.svg"
        open(fn, "w", encoding="utf-8").write(svg)
        print(f"已生成 {fn}")


if __name__ == "__main__":
    main()
