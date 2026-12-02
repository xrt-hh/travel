#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""验证 CHECK 约束确实拦截非法数据。"""
import os
import re
import shutil
import subprocess

MYSQL = r"D:\mysql-9.3.0-winx64\mysql-9.3.0-winx64\bin\mysql.exe"
TMP = r"D:\mysql_tmp"
os.makedirs(TMP, exist_ok=True)
CNF = os.path.join(TMP, "my.cnf")
BASE = os.path.dirname(os.path.abspath(__file__))

src = open(r"D:\campus-market\campus-market-backend\src\main\resources\application.yml",
           encoding="utf-8", errors="ignore").read()
pw = re.search(r"password:\s*(\S+)", src).group(1)
with open(CNF, "w", encoding="utf-8") as f:
    f.write("[client]\nuser=root\n")
    f.write('password="%s"\n' % pw.replace("\\", "\\\\").replace('"', '\\"'))
    f.write("default-character-set=utf8mb4\n")
os.chmod(CNF, 0o600)


def q(sql, label):
    """返回 True 表示未报错（合法数据放行）；False 表示被数据库拒绝。"""
    p = subprocess.run([MYSQL, "--defaults-file=" + CNF, "-e", sql],
                       capture_output=True, text=True, encoding="utf-8",
                       errors="replace", timeout=90)
    err = p.stderr.strip()
    blocked = bool(err) and "ERROR" in err
    status = "已拦截" if blocked else "放行"
    print(f"[{status}] {label}")
    if err:
        print(f"         {err.splitlines()[-1][:150]}")
    return not blocked


shutil.copyfile(os.path.join(BASE, "schema.sql"), os.path.join(TMP, "schema.sql"))
subprocess.run([MYSQL, "--defaults-file=" + CNF, "-e",
                "source " + os.path.join(TMP, "schema.sql").replace("\\", "/")],
               capture_output=True, text=True, timeout=90)

base = """
USE travel_social;
INSERT INTO user (phone,email,password,nickname) VALUES ('13900000001','a@t.com','x','甲');
"""
subprocess.run([MYSQL, "--defaults-file=" + CNF, "-e", base], capture_output=True, text=True, timeout=60)

print("=== 合法数据应全部插入成功 ===")
ok = []
ok.append(q("""USE travel_social;
INSERT INTO recruit (owner_id,recruit_type,title,destination_id,budget_min,budget_max,
 days,start_date,end_date,recruit_deadline,quota,backup_confirm_hours,status)
 VALUES (1,'normal','正常招募',NULL,2000,3000,3,'2026-12-01','2026-12-03',
 '2026-11-25 23:59:59',2,24,'recruiting');
""", "合法招募（日期顺序正确、预算下<=上、时限24h）"))

print()
print("=== 非法数据应全部被 CHECK 拦截 ===")
bad = []
bad.append(q("""USE travel_social;
INSERT INTO recruit (owner_id,recruit_type,title,destination_id,budget_min,budget_max,
 days,start_date,end_date,recruit_deadline,quota,backup_confirm_hours,status)
 VALUES (1,'normal','结束早于出发',NULL,2000,3000,3,'2026-12-05','2026-12-01',
 '2026-11-25 23:59:59',2,24,'recruiting');
""", "结束日期早于出发日期"))

bad.append(q("""USE travel_social;
INSERT INTO recruit (owner_id,recruit_type,title,destination_id,budget_min,budget_max,
 days,start_date,end_date,recruit_deadline,quota,backup_confirm_hours,status)
 VALUES (1,'normal','招募截止晚于出发',NULL,2000,3000,3,'2026-12-01','2026-12-03',
 '2026-12-05 23:59:59',2,24,'recruiting');
""", "招募截止时间晚于出发日期"))

bad.append(q("""USE travel_social;
INSERT INTO recruit (owner_id,recruit_type,title,destination_id,budget_min,budget_max,
 days,start_date,end_date,recruit_deadline,quota,backup_confirm_hours,status)
 VALUES (1,'normal','预算倒挂',NULL,3000,2000,3,'2026-12-01','2026-12-03',
 '2026-11-25 23:59:59',2,24,'recruiting');
""", "预算上限小于下限"))

bad.append(q("""USE travel_social;
INSERT INTO recruit (owner_id,recruit_type,title,destination_id,budget_min,budget_max,
 days,start_date,end_date,recruit_deadline,quota,backup_confirm_hours,status)
 VALUES (1,'normal','时限超界',NULL,2000,3000,3,'2026-12-01','2026-12-03',
 '2026-11-25 23:59:59',2,2,'recruiting');
""", "递补确认时限 2 小时（低于 6 小时下界）"))

bad.append(q("""USE travel_social;
INSERT INTO recruit (owner_id,recruit_type,title,destination_id,budget_min,budget_max,
 days,start_date,end_date,recruit_deadline,quota,backup_confirm_hours,status)
 VALUES (1,'normal','名额为零',NULL,2000,3000,3,'2026-12-01','2026-12-03',
 '2026-11-25 23:59:59',0,24,'recruiting');
""", "名额为 0"))

bad.append(q("""USE travel_social;
INSERT INTO trip (recruit_id,title,status,version_seq) VALUES (1,'T','co_building',1);
INSERT INTO trip_day (trip_id,day_index,title) VALUES (1,1,'D1');
INSERT INTO trip_item (trip_id,day_id,name,item_type,start_time,end_time,sort_order)
 VALUES (1,1,'竹筏','spot','14:00','10:00',1);
""", "地点项结束时间早于开始时间"))

bad.append(q("""USE travel_social;
INSERT INTO edit_lock (trip_id,day_id,time_slot,user_id,lock_time,expire_time)
 VALUES (1,1,'09:00-11:00',1,NOW(),DATE_SUB(NOW(),INTERVAL 1 MINUTE));
""", "编辑锁过期时间早于加锁时间"))

bad.append(q("""USE travel_social;
INSERT INTO vote (trip_id,day_id,initiator_id,status,majority_rule,tie_rule,deadline)
 VALUES (1,1,1,'voting','relative_plurality','invalid',DATE_SUB(NOW(),INTERVAL 1 DAY));
""", "投票截止时间早于创建时间"))

print()
print("=== 汇总 ===")
print(f"合法数据被放行:   {sum(ok)}/{len(ok)}  （期望 {len(ok)}/{len(ok)}）")
print(f"非法数据被拦截:   {len(bad) - sum(bad)}/{len(bad)}  （期望 {len(bad)}/{len(bad)}）")
allgood = sum(ok) == len(ok) and sum(bad) == 0
print("结论:", "全部符合预期" if allgood else "存在偏差，需修正")

# 确认非法数据确实未落库
p = subprocess.run([MYSQL, "--defaults-file=" + CNF, "-e",
                    "USE travel_social; SELECT COUNT(*) AS recruit_cnt FROM recruit;"],
                   capture_output=True, text=True, encoding="utf-8", timeout=60)
print("招募表实际行数（应仅 1 条合法数据）:", p.stdout.strip())

subprocess.run([MYSQL, "--defaults-file=" + CNF, "-e", "DROP DATABASE IF EXISTS travel_social;"],
               capture_output=True, text=True, timeout=60)
