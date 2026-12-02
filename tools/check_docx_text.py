#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""直接解析 docx 的 document.xml，确认 CHECK 条件文本是否真的落在文档里。"""
import re
import sys
import zipfile
import xml.etree.ElementTree as ET

W = "{http://schemas.openxmlformats.org/wordprocessingml/2006/main}"

path = sys.argv[1]
targets = [t for t in sys.argv[2:]] or [
    "end_date >= start_date",
    "budget_max >= budget_min",
    "day_index >= 1",
    "end_time >= start_time",
    "version_no >= 1",
    "deadline > created_at",
    "expire_time > lock_time",
    "queue_no >= 1",
]

with zipfile.ZipFile(path) as z:
    xml = z.read("word/document.xml")

root = ET.fromstring(xml)
texts = []
for p in root.iter(W + "p"):
    buf = []
    for t in p.iter(W + "t"):
        buf.append(t.text or "")
    line = "".join(buf)
    if line.strip():
        texts.append(line)

print(f"文档段落数: {len(texts)}")
print()
for tgt in targets:
    hit = any(tgt in line for line in texts)
    # 也看看去掉空格的形态
    hit2 = any(tgt.replace(" ", "") in line.replace(" ", "") for line in texts)
    print(f"  [{'存在' if hit or hit2 else '缺失'}] {tgt}")

print()
print("--- 含 'start_date' 或 'created_at' 的原始段落 ---")
for line in texts:
    if "start_date" in line or "created_at" in line or "lock_time" in line:
        print("  ", repr(line[:90]))
