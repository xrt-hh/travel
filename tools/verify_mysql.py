#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""在真实 MySQL 上执行 schema.sql 并做结构校验。"""
import os
import re
import shutil
import subprocess
import sys

MYSQL = r"D:\mysql-9.3.0-winx64\mysql-9.3.0-winx64\bin\mysql.exe"
# mysql 客户端无法处理含中文的路径，临时文件放纯 ASCII 目录
TMP = r"D:\mysql_tmp"
os.makedirs(TMP, exist_ok=True)
BASE = os.path.dirname(os.path.abspath(__file__))
CNF = os.path.join(TMP, "my.cnf")
SQL = os.path.join(BASE, "schema.sql")

src = open(r"D:\campus-market\campus-market-backend\src\main\resources\application.yml",
           encoding="utf-8", errors="ignore").read()
m = re.search(r"password:\s*(\S+)", src)
if not m:
    sys.exit("未找到本地 MySQL 密码")
pw = m.group(1)

with open(CNF, "w", encoding="utf-8") as f:
    f.write("[client]\n")
    f.write("user=root\n")
    f.write('password="%s"\n' % pw.replace("\\", "\\\\").replace('"', '\\"'))
    f.write("default-character-set=utf8mb4\n")

os.chmod(CNF, 0o600)


def run(sql_text, label):
    p = subprocess.run(
        [MYSQL, "--defaults-file=" + CNF, "-e", sql_text],
        capture_output=True, text=True, encoding="utf-8", errors="replace", timeout=90)
    print(f"--- {label} (exit {p.returncode}) ---")
    if p.stdout.strip():
        print(p.stdout.strip())
    if p.stderr.strip():
        print("STDERR:", p.stderr.strip())
    return p.returncode, p.stdout, p.stderr


# 1) 执行 DDL：把 SQL 复制到 ASCII 目录后 source
shutil.copyfile(SQL, os.path.join(TMP, "schema.sql"))
run("source " + os.path.join(TMP, "schema.sql").replace("\\", "/"), "执行 schema.sql")

# 2) 校验表结构
run("""
SELECT COUNT(*) AS table_count FROM information_schema.tables
 WHERE table_schema='travel_social' AND table_type='BASE TABLE';
""", "表数量")

run("""
SELECT table_name AS tbl, table_rows AS approx_rows,
       (SELECT COUNT(*) FROM information_schema.columns c
         WHERE c.table_schema=t.table_schema AND c.table_name=t.table_name) AS cols
  FROM information_schema.tables t
 WHERE t.table_schema='travel_social' AND t.table_type='BASE TABLE'
 ORDER BY table_name;
""", "各表字段数")

run("""
SELECT table_name AS tbl, index_name AS idx, GROUP_CONCAT(column_name ORDER BY seq_in_index) AS cols,
       non_unique AS non_uniq
  FROM information_schema.statistics
 WHERE table_schema='travel_social'
 GROUP BY table_name, index_name, non_unique
 ORDER BY table_name, non_unique, index_name;
""", "索引清单")

run("""
SELECT table_name AS tbl, column_name AS col, data_type AS typ,
       is_nullable AS nullable, column_comment AS comment
  FROM information_schema.columns
 WHERE table_schema='travel_social'
   AND table_name IN ('member','edit_lock','trip_version','vote','recruit')
   AND column_name IN ('member_role','expire_time','snapshot','change_detail',
                       'tie_rule','status','destination_visible','revealed')
 ORDER BY table_name, ordinal_position;
""", "关键列抽查")

run("SELECT DEFAULT_CHARACTER_SET_NAME AS cs, DEFAULT_COLLATION_NAME AS coll FROM information_schema.schemata WHERE schema_name='travel_social';",
    "库字符集")

# 3) 清理（保留库名，删测试库）
run("DROP DATABASE IF EXISTS travel_social;", "清理测试库")
print("\n完成")
