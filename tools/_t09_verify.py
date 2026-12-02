"""T0.9 收尾：清理误建库 + 全量验证（账号、库、约束、密钥不入库）。"""
import os
import subprocess

MYSQL = r"D:\mysql-9.3.0-winx64\mysql-9.3.0-winx64\bin\mysql.exe"
CNF = r"D:\mysql_tmp_cnf.txt"
DB = "travel_bishe"
USER = "travel_bishe"
WS = r"D:\WorkBuddy\旅行毕设"


def q(sql, label=None):
    p = subprocess.run([MYSQL, "--defaults-file=" + CNF, "-e", sql],
                       capture_output=True, text=True, encoding="utf-8",
                       errors="replace", timeout=120)
    err = (p.stderr or "").strip()
    out = (p.stdout or "").strip()
    if label:
        print("[%s] %s" % ("FAIL" if (err and "ERROR" in err) else " OK", label))
        if err and "ERROR" in err:
            print("        " + err.splitlines()[-1][:160])
    return out, err


print("=== 1) 清理误建的 travel_social 库 ===")
out, err = q("SHOW TABLES FROM `travel_social`;")
n = len([l for l in out.splitlines()[1:] if l.strip()]) if out else 0
print("  travel_social 中有 %d 张表" % n)
if n:
    q("DROP DATABASE `travel_social`;", "已删除 travel_social 库")
else:
    q("DROP DATABASE IF EXISTS `travel_social`;", "travel_social 为空库，直接删除")

out, _ = q("SHOW DATABASES;")
dbs = [l for l in out.splitlines()[1:] if l.strip()]
print("  剩余数据库：%s" % ", ".join(dbs))
print("  travel_social 是否已清除：%s" % ("否" if "travel_social" in dbs else "是"))

print("")
print("=== 2) travel_bishe 库完整性终检 ===")
out, _ = q("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='%s';" % DB)
print("  表数：%s / 24" % out.splitlines()[-1])
out, _ = q("SELECT COUNT(*) FROM information_schema.table_constraints "
           "WHERE table_schema='%s' AND constraint_type='UNIQUE';" % DB)
print("  UNIQUE：%s / 9" % out.splitlines()[-1])
out, _ = q("SELECT COUNT(*) FROM information_schema.table_constraints "
           "WHERE table_schema='%s' AND constraint_type='CHECK';" % DB)
print("  CHECK：%s / 12" % out.splitlines()[-1])
out, _ = q("SELECT COUNT(*) FROM information_schema.table_constraints "
           "WHERE table_schema='%s' AND constraint_type='PRIMARY KEY';" % DB)
print("  PRIMARY KEY：%s / 24" % out.splitlines()[-1])
out, _ = q("SELECT COUNT(*) FROM information_schema.referential_constraints "
           "WHERE constraint_schema='%s';" % DB)
print("  FOREIGN KEY：%s" % out.splitlines()[-1])
out, _ = q("SELECT COUNT(*) FROM information_schema.columns WHERE table_schema='%s';" % DB)
print("  字段总数：%s" % out.splitlines()[-1])

print("")
print("=== 3) 账号权限边界复核（travel_bishe 不得有全局权限）===")
out, _ = q("SHOW GRANTS FOR '%s'@'localhost';" % USER)
for line in out.splitlines():
    if line.strip():
        print("  " + line.strip())

print("")
print("=== 4) application-local.yml 是否被 git 忽略 ===")
p = subprocess.run(["git", "-C", WS, "check-ignore", "-v",
                    "server/src/main/resources/application-local.yml"],
                   capture_output=True, text=True, encoding="utf-8",
                   errors="replace", timeout=60)
print("  " + (p.stdout or "").strip() or "  [FAIL] 未被忽略")
if p.returncode != 0:
    print("  [FAIL] application-local.yml 未被忽略 —— 必须修复")

print("")
print("=== 5) 密钥扫描（当前已入库文件不应含明文口令）===")
import re
pat = re.compile(r"(sk-[A-Za-z0-9]{16,}|password\s*[:=]\s*['\"]?[A-Za-z0-9!@#$%^&*_\-]{8,})")
hits = []
for root, dirs, files in os.walk(WS):
    dirs[:] = [d for d in dirs if d not in
               (".git", "node_modules", "target", "output", ".workbuddy")]
    for f in files:
        if f.endswith((".md", ".yml", ".yaml", ".sql", ".java", ".xml", ".js", ".vue")):
            p2 = os.path.join(root, f)
            try:
                txt = open(p2, encoding="utf-8", errors="ignore").read()
            except Exception:
                continue
            for m in pat.finditer(txt):
                hits.append((os.path.relpath(p2, WS), m.group(0)[:40]))
if hits:
    for h in hits:
        print("  [!] %s -> %s" % h)
else:
    print("  干净 —— 无明文口令/密钥")

print("")
print("=== 6) 最终环境快照 ===")
p3 = subprocess.run(["df", "-h", "/c", "/d"], capture_output=True, text=True, timeout=60)
for line in p3.stdout.splitlines():
    print("  " + line)
