#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
在真实 MySQL 上验证三个关键唯一约束的实际行为。
这是深档 M2（名额并发控制）的设计前提——若唯一约束不生效，整个防超卖方案不成立。
"""
import os
import re
import subprocess
import sys
import shutil

MYSQL = r"D:\mysql-9.3.0-winx64\mysql-9.3.0-winx64\bin\mysql.exe"
TMP = r"D:\mysql_tmp"
os.makedirs(TMP, exist_ok=True)
CNF = os.path.join(TMP, "my.cnf")

src = open(r"D:\campus-market\campus-market-backend\src\main\resources\application.yml",
           encoding="utf-8", errors="ignore").read()
pw = re.search(r"password:\s*(\S+)", src).group(1)
with open(CNF, "w", encoding="utf-8") as f:
    f.write("[client]\nuser=root\n")
    f.write('password="%s"\n' % pw.replace("\\", "\\\\").replace('"', '\\"'))
    f.write("default-character-set=utf8mb4\n")
os.chmod(CNF, 0o600)


def q(sql, label):
    p = subprocess.run([MYSQL, "--defaults-file=" + CNF, "-e", sql],
                       capture_output=True, text=True, encoding="utf-8",
                       errors="replace", timeout=90)
    print(f"--- {label} ---")
    print(p.stdout.strip() or "(无输出)")
    if p.stderr.strip():
        print("STDERR:", p.stderr.strip())
    return p.stdout


shutil.copyfile(os.path.join(os.path.dirname(os.path.abspath(__file__)), "schema.sql"),
                os.path.join(TMP, "schema.sql"))
subprocess.run([MYSQL, "--defaults-file=" + CNF, "-e",
                "source " + os.path.join(TMP, "schema.sql").replace("\\", "/")],
               capture_output=True, text=True, timeout=90)

q("USE travel_social; SELECT '建表完成' AS step;", "步骤1 建表")

# --- 准备基础数据 ---
q("""
USE travel_social;
INSERT INTO user (phone,email,password,nickname,gender,age_range,city,role)
 VALUES ('13800000001','u1@t.com','x','用户甲',1,'20-25','南宁','user'),
        ('13800000002','u2@t.com','x','用户乙',2,'25-30','桂林','user');
INSERT INTO place (name,city,province,lng,lat,place_type,duration_min,avg_cost)
 VALUES ('漓江竹筏','桂林','广西',110.2900000,25.2736000,'spot',120,168),
        ('阳朔西街','桂林','广西',110.4950000,24.7780000,'spot',180,0),
        ('柳州螺蛳粉','柳州','广西',109.4150000,24.3250000,'meal',60,35);
INSERT INTO tag (name,tag_type) VALUES ('山水','theme'),('美食','theme');
INSERT INTO recruit (owner_id,recruit_type,title,description,destination_id,
  budget_min,budget_max,days,start_date,end_date,recruit_deadline,quota,
  backup_confirm_hours,status,gender_req,age_req,fitness_req)
 VALUES (1,'normal','清明桂林三日','测试用',1,2000,3000,3,'2026-12-01','2026-12-03',
  '2026-11-25 23:59:59',2,24,'recruiting',NULL,NULL,NULL);
SELECT id AS recruit_id, quota, status FROM recruit;
""", "步骤2 基础数据")

# --- 验证 1：member 唯一约束防重复报名 ---
q("""
USE travel_social;
INSERT INTO member (recruit_id,user_id,member_role) VALUES (1,1,'member');
""", "步骤3a 首次插入成员（应成功）")

q("""
USE travel_social;
INSERT INTO member (recruit_id,user_id,member_role) VALUES (1,1,'member');
""", "步骤3b 重复插入同一用户（应被唯一约束拒绝）")

# --- 验证 2：edit_lock 同键唯一 ---
q("""
USE travel_social;
INSERT INTO trip (recruit_id,title,status,version_seq) VALUES (1,'测试行程','co_building',1);
INSERT INTO trip_day (trip_id,day_index,title) VALUES (1,1,'Day1');
INSERT INTO edit_lock (trip_id,day_id,time_slot,user_id,lock_time,expire_time)
 VALUES (1,1,'09:00-11:00',1,NOW(),DATE_ADD(NOW(),INTERVAL 5 MINUTE));
""", "步骤4a 首次获取编辑锁（应成功）")

q("""
USE travel_social;
INSERT INTO edit_lock (trip_id,day_id,time_slot,user_id,lock_time,expire_time)
 VALUES (1,1,'09:00-11:00',2,NOW(),DATE_ADD(NOW(),INTERVAL 5 MINUTE));
""", "步骤4b 另一用户抢同键锁（应被拒绝）")

q("""
USE travel_social;
INSERT INTO edit_lock (trip_id,day_id,time_slot,user_id,lock_time,expire_time)
 VALUES (1,1,'14:00-16:00',2,NOW(),DATE_ADD(NOW(),INTERVAL 5 MINUTE));
""", "步骤4c 另一用户锁不同时段（应成功，证明双键粒度）")

# --- 验证 3：一人一票 ---
q("""
USE travel_social;
INSERT INTO vote (trip_id,day_id,initiator_id,status,majority_rule,tie_rule,deadline)
 VALUES (1,1,1,'voting','relative_plurality','invalid',DATE_ADD(NOW(),INTERVAL 1 DAY));
INSERT INTO vote_option (vote_id,name) VALUES (1,'漓江竹筏'),(1,'阳朔西街');
INSERT INTO vote_ballot (vote_id,option_id,user_id) VALUES (1,1,1);
""", "步骤5a 首次投票（应成功）")

q("""
USE travel_social;
INSERT INTO vote_ballot (vote_id,option_id,user_id) VALUES (1,2,1);
""", "步骤5b 同一用户再投（应被拒绝）")

# --- 验证 4：版本号唯一 ---
q("""
USE travel_social;
INSERT INTO trip_version (trip_id,version_no,snapshot,editor_id,editor_name,change_summary)
 VALUES (1,1,'{}',1,'用户甲','初版');
""", "步骤6a 首次版本（应成功）")

q("""
USE travel_social;
INSERT INTO trip_version (trip_id,version_no,snapshot,editor_id,editor_name,change_summary)
 VALUES (1,1,'{}',1,'用户甲','重复版本号');
""", "步骤6b 重复版本号（应被拒绝）")

# --- 验证 5：日期约束的模型层保障 ---
q("""
USE travel_social;
SELECT 'end_date < start_date 由应用层校验（DDL 层为 MySQL 8.0.16+ CHECK 约束）' AS note;
""", "步骤7 日期约束说明")

# --- 汇总 ---
q("""
USE travel_social;
SELECT 'member' AS tbl, COUNT(*) AS cnt FROM member
UNION ALL SELECT 'edit_lock', COUNT(*) FROM edit_lock
UNION ALL SELECT 'vote_ballot', COUNT(*) FROM vote_ballot
UNION ALL SELECT 'trip_version', COUNT(*) FROM trip_version
UNION ALL SELECT 'vote_option', COUNT(*) FROM vote_option;
""", "步骤8 数据行数汇总（验证被拒绝的插入确实未落库）")

q("DROP DATABASE IF EXISTS travel_social;", "步骤9 清理测试库")
print("\n完成")
