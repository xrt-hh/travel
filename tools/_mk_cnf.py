"""从 campus-market 的本地配置中提取 MySQL root 密码，写入临时 defaults-file。
密码不打印到 stdout。"""
import re
import sys

SRC = r"D:\campus-market\campus-market-backend\src\main\resources\application-local.yml"
CNF = r"D:\mysql_tmp_cnf.txt"

with open(SRC, encoding="utf-8", errors="ignore") as f:
    lines = f.read().split("\n")

pw = None
for line in lines:
    m = re.match(r"^\s*password\s*:\s*(.+?)\s*$", line)
    if m:
        raw = m.group(1).strip()
        # 去掉可能的引号
        if raw and raw[0] in "\"'":
            q = raw[0]
            raw = raw[1:]
            if raw.endswith(q):
                raw = raw[:-1]
        if raw:
            pw = raw
            break

if not pw:
    print("FAIL: 未能解析出密码")
    sys.exit(1)

esc = pw.replace("\\", "\\\\").replace('"', '\\"')
with open(CNF, "w", encoding="utf-8") as f:
    f.write('[client]\nuser=root\npassword="%s"\ndefault-character-set=utf8mb4\n' % esc)

print("OK: 已生成 defaults-file（密码长度 %d，未打印）" % len(pw))
