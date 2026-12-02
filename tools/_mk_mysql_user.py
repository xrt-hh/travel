"""生成 travel_bishe 数据库与独立账号，密码落 application-local.yml（不入库）。
密码用 Python secrets 生成，含大小写字母、数字与 - _（避开 YAML / SQL / Shell 转义敏感字符）。"""
import os
import secrets
import string
import subprocess

MYSQL = r"D:\mysql-9.3.0-winx64\mysql-9.3.0-winx64\bin\mysql.exe"
CNF = r"D:\mysql_tmp_cnf.txt"
DB = "travel_bishe"
USER = "travel_bishe"

ALPHABET = string.ascii_letters + string.digits + "-_"


def gen_password(length=20):
    """保证至少含大小写字母、数字各一个，其余随机。"""
    while True:
        pw = "".join(secrets.choice(ALPHABET) for _ in range(length))
        if (any(c.islower() for c in pw)
                and any(c.isupper() for c in pw)
                and any(c.isdigit() for c in pw)):
            return pw


def run_sql(sql, label):
    p = subprocess.run([MYSQL, "--defaults-file=" + CNF, "-e", sql],
                       capture_output=True, text=True, encoding="utf-8",
                       errors="replace", timeout=120)
    err = (p.stderr or "").strip()
    if err and "ERROR" in err:
        print("[FAIL] %s -> %s" % (label, err.splitlines()[-1][:160]))
        return False
    print("[ OK ] %s" % label)
    return True


pw = gen_password(20)
print("已生成 20 位强密码（不打印明文）")

# 1) 建库：显式 utf8mb4 + utf8mb4_general_ci（与 schema.sql 一致）
ok = run_sql(
    "CREATE DATABASE IF NOT EXISTS `%s` CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;"
    % DB,
    "创建数据库 %s（utf8mb4 / utf8mb4_general_ci）" % DB)

# 2) 建账号：同时给 localhost 与 127.0.0.1，规避 MySQL8 TCP 反查主机名问题
for host in ("localhost", "127.0.0.1"):
    ok &= run_sql(
        "CREATE USER IF NOT EXISTS '%s'@'%s' IDENTIFIED BY '%s';"
        % (USER, host, pw),
        "创建用户 %s@%s" % (USER, host))

# 3) 授权：仅限本库，不给全局权限
ok &= run_sql(
    "GRANT ALL PRIVILEGES ON `%s`.* TO '%s'@'localhost';" % (DB, USER),
    "授权 %s@localhost（库级 ALL）" % USER)
ok &= run_sql(
    "GRANT ALL PRIVILEGES ON `%s`.* TO '%s'@'127.0.0.1';" % (DB, USER),
    "授权 %s@127.0.0.1（库级 ALL）" % USER)
run_sql("FLUSH PRIVILEGES;", "刷新权限")

if not ok:
    raise SystemExit("建库建号过程中有步骤失败，请检查上方输出")

# 4) 写配置：server/src/main/resources/application-local.yml（.gitignore 已排除）
cfg_dir = r"D:\WorkBuddy\旅行毕设\server\src\main\resources"
os.makedirs(cfg_dir, exist_ok=True)
cfg = os.path.join(cfg_dir, "application-local.yml")

content = """# ============================================================
# 本地开发配置 —— 已被 .gitignore 排除，严禁提交到版本库
# 密钥类信息一律写在此文件，交付时随《配置说明》文档单独提供
# ============================================================
spring:
  datasource:
    url: jdbc:mysql://localhost:3306/travel_bishe?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true
    username: travel_bishe
    password: %s
    driver-class-name: com.mysql.cj.jdbc.Driver

# AI 接口密钥（DeepSeek，OpenAI 兼容）—— 未申请到时留空，系统自动降级为手动填写
ai:
  api-key:
  base-url: https://api.deepseek.com
  model: deepseek-chat

# 邮箱 SMTP（个人邮箱授权码）—— 未申请到时留空，邮箱验证走「验证码存库」伪验证
mail:
  host:
  username:
  authorization-code:
  from:
"""

with open(cfg, "w", encoding="utf-8") as f:
    f.write(content % pw)

print("")
print("已写入配置：%s" % cfg)
print("该文件已被 .gitignore 排除（application-local.yml）")

# 5) 用新账号实测连接
p = subprocess.run(
    [MYSQL, "-u", USER, "-p%s" % pw, "-h", "127.0.0.1", "--connect-timeout=10",
     "-e", "SELECT DATABASE() FROM DUAL; USE `%s`; SHOW TABLES;" % DB],
    capture_output=True, text=True, encoding="utf-8", errors="replace", timeout=120)
err = (p.stderr or "").strip()
if err and "ERROR" in err:
    print("[FAIL] 新账号实测连接失败 -> %s" % err.splitlines()[-1][:160])
    raise SystemExit(1)
print("[ OK ] 新账号 %s 实测连接成功，可访问库 %s" % (USER, DB))
print("     授权范围校验：")
p2 = subprocess.run(
    [MYSQL, "--defaults-file=" + CNF, "-e",
     "SHOW GRANTS FOR '%s'@'localhost';" % USER],
    capture_output=True, text=True, encoding="utf-8", errors="replace", timeout=120)
for line in (p2.stdout or "").splitlines():
    if line.strip():
        print("       " + line.strip())
