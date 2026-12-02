"""把 schema.sql 应用到 travel_bishe 库，并检查此前验证是否在其它库留下残留表。"""
import os
import subprocess

MYSQL = r"D:\mysql-9.3.0-winx64\mysql-9.3.0-winx64\bin\mysql.exe"
CNF = r"D:\mysql_tmp_cnf.txt"
DB = "travel_bishe"
SCHEMA = r"D:\WorkBuddy\旅行毕设\数据库设计\schema.sql"
# MySQL 客户端无法打开含中文的路径，先复制到纯 ASCII 临时目录再执行
SCHEMA_ASCII = r"D:\bishe_tmp\schema.sql"


def q(sql, label=None):
    p = subprocess.run([MYSQL, "--defaults-file=" + CNF, "-e", sql],
                       capture_output=True, text=True, encoding="utf-8",
                       errors="replace", timeout=120)
    err = (p.stderr or "").strip()
    out = (p.stdout or "").strip()
    if label:
        if err and "ERROR" in err:
            print("[FAIL] %s -> %s" % (label, err.splitlines()[-1][:160]))
        else:
            print("[ OK ] %s" % label)
    return out, err


print("=== 1) 此前验证时残留表排查 ===")
dbs = ["campus_market", "cloudisk", "db_aps", "elearning", "schoolmanagement",
       "student_db"]
residue = []
for db in dbs:
    out, _ = q("SELECT COUNT(*) FROM information_schema.tables "
               "WHERE table_schema='%s' AND table_name IN "
               "('recruit','trip','trip_day','trip_item','member','application',"
               "'edit_lock','trip_version','place','vote','waitlist','user');" % db)
    n = out.splitlines()[-1] if out else "0"
    if n not in ("0", ""):
        residue.append((db, n))
        print("  [!] %s 中发现 %s 张本项目表" % (db, n))
if not residue:
    print("  干净 —— 其它库中无本项目残留表")

print("")
print("=== 2) 正式应用到 travel_bishe ===")
with open(SCHEMA, encoding="utf-8") as f:
    sql = f.read()
print("schema.sql 体积：%d 字节，%d 条语句" % (len(sql), sql.count(";")))

# 先清空库保证干净
q("DROP DATABASE IF EXISTS `%s`;" % DB, "清空旧库")
q("CREATE DATABASE `%s` CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;" % DB,
  "重建库 %s" % DB)

# 用 source 执行（避免 stdin 重定向挂起）；先复制到 ASCII 路径
import shutil
os.makedirs(r"D:\bishe_tmp", exist_ok=True)
shutil.copyfile(SCHEMA, SCHEMA_ASCII)
p = subprocess.run(
    [MYSQL, "--defaults-file=" + CNF, "-D", DB,
     "-e", "source " + SCHEMA_ASCII.replace("\\", "/")],
    capture_output=True, text=True, encoding="utf-8", errors="replace", timeout=300)
err = (p.stderr or "").strip()
if err and "ERROR" in err:
    print("[FAIL] schema 执行 -> %s" % err.splitlines()[-1][:200])
    raise SystemExit(1)
print("[ OK ] schema.sql 执行成功")

print("")
print("=== 3) 结果核对 ===")
out, _ = q("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='%s';" % DB)
print("  建表数：%s（期望 24）" % out.splitlines()[-1])

out, _ = q("SELECT COUNT(*) FROM information_schema.table_constraints "
           "WHERE table_schema='%s' AND constraint_type='UNIQUE';" % DB)
print("  UNIQUE 约束：%s（期望 9）" % out.splitlines()[-1])

out, _ = q("SELECT COUNT(*) FROM information_schema.table_constraints "
           "WHERE table_schema='%s' AND constraint_type='CHECK';" % DB)
print("  CHECK 约束：%s（期望 8）" % out.splitlines()[-1])

out, _ = q("SELECT COUNT(*) FROM information_schema.statistics "
           "WHERE table_schema='%s' AND index_type='BTREE';" % DB)
print("  索引条目（含主键）：%s" % out.splitlines()[-1])

out, _ = q("SELECT DEFAULT_CHARACTER_SET_NAME, DEFAULT_COLLATION_NAME "
           "FROM information_schema.schemata WHERE schema_name='%s';" % DB)
print("  库字符集：%s" % " / ".join(out.splitlines()[-1].split("\t")))

print("")
print("  表清单：")
out, _ = q("SELECT table_name, table_comment FROM information_schema.tables "
           "WHERE table_schema='%s' ORDER BY table_name;" % DB)
for line in out.splitlines()[1:]:
    if line.strip():
        parts = line.split("\t")
        print("    %-22s %s" % (parts[0], parts[1] if len(parts) > 1 else ""))
