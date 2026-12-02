#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
由 model.py 生成 draw.io (.drawio) ER 图。

产出 4 页：
  1. 总体 E-R 图（全部 24 表，仅表名 + 关键外键，鸟瞰关系）
  2. 核心业务域（user / recruit / application / member / waitlist / trip）
  3. 行程协作域（trip_day / trip_item / trip_version / edit_lock / vote / vote_option / vote_ballot / checklist_item）
  4. 基础与支撑域（place / tag / recruit_tag / notification / ai_suggestion / operation_log / fulfillment_record / favorite / rollback_request / transfer_request）

draw.io ER 约定：
  - 实体用 shape=er / entity 矩形（rx + 蓝色边框）
  - 关系基数用 crow's foot：endArrow=ERmany / ERone / ERzeroToMany
  - 属性在分域图中以独立小表呈现，符合毕设要求「ER 图要有实体、属性和关系」
"""
import html
import sys
from collections import OrderedDict
from model import T, RELATIONS, DOMAINS

HEAD_FILL = "#dae8fc"
HEAD_STROKE = "#6c8ebf"
ATTR_FILL = "#f5f5f5"
ATTR_STROKE = "#666666"
REL_COLOR = "#4d4d4d"

ER_STYLE = (
    "shape=swimlane;html=1;childLayout=stackLayout;horizontalStack=0;"
    "resizeParent=1;resizeParentMax=0;horizontal=1;startSize=28;"
    "fillColor=%s;strokeColor=%s;fontSize=13;fontStyle=1;swimlaneFillColor=%s;"
    "fontColor=#1F3864;collapsible=0;marginBottom=0;"
)

ATTR_STYLE = (
    "text;html=1;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;"
    "spacingLeft=6;spacingRight=6;overflow=hidden;points=[[0,0.5],[1,0.5]];"
    "portConstraint=eastwest;fontSize=11;fontColor=#333333;"
)

ER_EDGE = (
    "edgeStyle=orthogonalEdgeStyle;rounded=1;html=1;jettySize=auto;orthogonalLoop=1;"
    "startArrow=ERone;startFill=0;endArrow=ERmany;endFill=0;"
    "strokeColor=%s;fontSize=10;fontColor=#555555;labelBackgroundColor=#FFFFFF;"
)

PKG = {
    "PK": "PK",
    "FK": "FK",
    "UK": "UK",
    "IDX": "",
}


def esc(s):
    return html.escape(str(s), quote=True)


def attr_text(col):
    """属性行文本：列名 类型 键标记 说明"""
    name, typ, key, null, dflt, desc = col
    tags = []
    if key == "PK":
        tags.append("PK")
    elif key == "FK":
        tags.append("FK")
    elif key == "UK":
        tags.append("UK")
    nullmark = "" if null == "N" else " NULL"
    txt = f"{name} : {typ}{nullmark}"
    if tags:
        txt += "  [" + ",".join(tags) + "]"
    if desc:
        txt += f"\n{desc}"
    return txt


def build_entity(mx_id, table, x, y, w, with_attrs=True, parent=None):
    """生成一个 ER 实体（swimlane），返回其全部 mxCell。"""
    meta = T[table]
    cells = []
    total_h = 28
    if with_attrs:
        rows = meta["cols"]
        # 每行高度按文本行数估算：含说明则两行
        h = 30
        total_h += h * len(rows)
    else:
        rows = None
        total_h = 28

    label = f"{table}\n{meta['cn']}"
    style = ER_STYLE % (HEAD_FILL, HEAD_STROKE, HEAD_FILL)
    attrs = ' parent="1" ' if parent is None else f' parent="{parent}" '
    if with_attrs:
        attrs += 'vertex="1" '
    else:
        attrs += 'vertex="1" '

    cells.append(
        f'<mxCell id="{mx_id}" value="{esc(label)}" style="{style}" {attrs.strip()}>'
        f'<mxGeometry x="{x}" y="{y}" width="{w}" height="{total_h}" as="geometry" />'
        f"</mxCell>"
    )

    if with_attrs:
        for i, col in enumerate(rows):
            cid = f"{mx_id}_a{i}"
            ty = ATTR_STYLE
            cells.append(
                f'<mxCell id="{cid}" value="{esc(attr_text(col))}" style="{ty}" '
                f'vertex="1" parent="{mx_id}">'
                f'<mxGeometry x="0" y="{28 + i * 30}" width="{w}" height="30" as="geometry" />'
                f"</mxCell>"
            )
    return cells


def build_edge(mx_id, src, dst, label, cardinality="1:N"):
    style = ER_EDGE % REL_COLOR
    if cardinality == "1:1":
        style = style.replace("endArrow=ERmany", "endArrow=ERone")
    lab = f"{label}（{cardinality}）" if cardinality else label
    return (
        f'<mxCell id="{mx_id}" value="{esc(lab)}" style="{style}" edge="1" '
        f'parent="1" source="{src}" target="{dst}">'
        f'<mxGeometry relative="1" as="geometry" />'
        f"</mxCell>"
    )


def page_xml(name, body_cells, w=2400, h=1600):
    inner = "\n        ".join(body_cells)
    return f"""  <diagram id="{name}" name="{name}">
    <mxGraphModel dx="1400" dy="900" grid="0" gridSize="10" guides="1" tooltips="1" connect="1" arrows="1" fold="1" page="1" pageScale="1" pageWidth="{w}" pageHeight="{h}" math="0" shadow="0">
      <root>
        <mxCell id="0" />
        <mxCell id="1" parent="0" />
        {inner}
      </root>
    </mxGraphModel>
  </diagram>"""


def page_overview():
    """总体图：24 表仅表名，按分组布局，关系线带基数。"""
    cells = []
    pos = {
        # 身份与基础
        "user": (60, 60),
        "place": (60, 220),
        "tag": (60, 380),
        "recruit_tag": (60, 540),
        # 招募与成员
        "recruit": (400, 60),
        "application": (400, 260),
        "member": (400, 460),
        "waitlist": (400, 660),
        "favorite": (400, 860),
        "transfer_request": (400, 1060),
        "fulfillment_record": (400, 1260),
        # 行程
        "trip": (760, 60),
        "trip_day": (760, 260),
        "trip_item": (760, 460),
        "trip_version": (760, 700),
        "edit_lock": (760, 900),
        "vote": (760, 1100),
        "vote_option": (760, 1330),
        "vote_ballot": (760, 1530),
        "checklist_item": (760, 1730),
        "rollback_request": (760, 1930),
        # 支撑
        "notification": (1120, 60),
        "ai_suggestion": (1120, 260),
        "operation_log": (1120, 460),
    }
    ids = {}
    for i, (tbl, (x, y)) in enumerate(pos.items()):
        ids[tbl] = f"ov_{tbl}"
        cells += build_entity(ids[tbl], tbl, x, y, 190, with_attrs=False)
    for i, (s, d, card, lab, sf, df) in enumerate(RELATIONS):
        if s in ids and d in ids:
            cells.append(build_edge(f"ove{i}", ids[s], ids[d], lab, card))
    # 说明
    cells.append(
        '<mxCell id="ov_note" value="总体 E-R 图（24 张表）&#10;'
        '任务书列定核心表 17 张：用户、招募、标签、报名申请、成员、候补队列、行程、行程天、地点、行程版本、编辑锁、投票、准备清单、通知、AI建议、操作日志、履约记录&#10;'
        '本设计另加支撑表 7 张：地点库、招募标签关联、投票候选地点、投票记录、回滚申请、团主转让申请、收藏&#10;'
        '分域图见后续三页，含完整属性" style="text;html=1;align=left;verticalAlign=top;'
        'fontSize=12;fontColor=#1F3864;" vertex="1" parent="1">'
        '<mxGeometry x="1400" y="60" width="440" height="120" as="geometry" /></mxCell>'
    )
    return page_xml("00-总体ER图", cells, 2000, 2400)


def page_domain(dname, tables):
    """分域图：域内表含完整属性；域外表以紧凑引用框出现，显示跨域关系。"""
    cells = []
    tset = set(tables)
    external = OrderedDict()
    for s, d, card, lab, sf, df in RELATIONS:
        if s in tset and d not in tset:
            external.setdefault(d, []).append((s, lab, card))
        elif d in tset and s not in tset:
            external.setdefault(s, []).append((d, lab, card))

    # 域内表：三列流式布局
    col_x = [40, 460, 880]
    col_h = [0, 0, 0]
    positions = {}
    for i, tbl in enumerate(tables):
        c = i % 3
        x = col_x[c]
        y = 40 + col_h[c]
        h = 28 + 30 * len(T[tbl]["cols"]) + 16
        positions[tbl] = (x, y)
        col_h[c] += h + 70

    ids = {}
    for tbl in tables:
        ids[tbl] = f"d_{tbl}"
        x, y = positions[tbl]
        cells += build_entity(ids[tbl], tbl, x, y, 300, with_attrs=True)

    # 域外表：紧凑引用框，排在右侧一列
    ext_x = 1340
    ext_y = 40
    for tbl, links in external.items():
        eid = f"x_{tbl}"
        meta = T[tbl]
        cells.append(
            f'<mxCell id="{eid}" value="{esc(tbl)}&#10;{esc(meta["cn"])}&#10;'
            f'&#10;{esc("、".join(f"{lab}（{c}）" for _, lab, c in links))}" '
            f'style="rounded=1;whiteSpace=wrap;html=1;fillColor=#F8F8F8;'
            f'strokeColor=#999999;dashed=1;fontSize=11;fontColor=#555555;align=left;'
            f'spacingLeft=8;verticalAlign=top;" vertex="1" parent="1">'
            f'<mxGeometry x="{ext_x}" y="{ext_y}" width="230" height="90" as="geometry" />'
            f"</mxCell>"
        )
        ext_y += 130

    for i, (s, d, card, lab, sf, df) in enumerate(RELATIONS):
        if s in tset and d in tset:
            cells.append(build_edge(f"de{i}", ids[s], ids[d], lab, card))
        elif s in tset and d in external:
            cells.append(build_edge(f"de{i}", ids[s], f"x_{d}", lab, card))
        elif d in tset and s in external:
            cells.append(build_edge(f"de{i}", f"x_{s}", ids[d], lab, card))

    return page_xml(f"{dname}", cells, 1650, 2200)


def main():
    out = ['<?xml version="1.0" encoding="UTF-8"?>',
           '<mxfile host="app.diagrams.net" agent="model-gen" type="device">']
    out.append(page_overview())
    for dname, tables in DOMAINS.items():
        out.append(page_domain(dname, tables))
    out.append("</mxfile>")

    path = "毕业设计数据库ER图.drawio"
    with open(path, "w", encoding="utf-8") as f:
        f.write("\n".join(out))
    print(f"已生成 {path}")
    print(f"页数: 1 + {len(DOMAINS)} = {1 + len(DOMAINS)}")
    print(f"大小: {sum(len(x) for x in out)} 字符")


if __name__ == "__main__":
    main()
