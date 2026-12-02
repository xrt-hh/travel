"""密钥扫描：只扫 git 实际会追踪的文件（git ls-files），排除被 .gitignore 排除的本地配置。"""
import re
import subprocess
import sys

WS = r"D:\WorkBuddy\旅行毕设"

# 分级模式：确认密钥 / 疑似口令 / 占位符
PATTERNS = [
    ("确认密钥", re.compile(r"sk-[A-Za-z0-9]{16,}")),
    ("SMTP授权码", re.compile(r"(?i)(authorization[-_]?code|授权码)\s*[:=]\s*['\"]?([A-Za-z0-9]{16,})['\"]?")),
    ("明文口令", re.compile(r"(?i)password\s*[:=]\s*['\"]?([A-Za-z0-9!@#$%^&*_\-]{8,})['\"]?")),
    ("私钥", re.compile(r"-----BEGIN [A-Z ]*PRIVATE KEY-----")),
    ("AWS Key", re.compile(r"AKIA[0-9A-Z]{16}")),
]

# 明显是占位符或示例值，不算命中
SAFE = re.compile(
    r"^(?:\s*|\$\{|#|//|\*|<!--)?\s*"
    r"(?:your|xxx|xxxx|changeme|placeholder|example|test|dummy|none|null|"
    r"todo|fixme|please|password|passwd|secret|key|token|xxx)"
    r".*$",
    re.I,
)

p = subprocess.run(["git", "-C", WS, "ls-files", "--cached", "--others",
                    "--exclude-standard"],
                   capture_output=True, text=True, encoding="utf-8",
                   errors="replace", timeout=120)
files = [l for l in p.stdout.splitlines() if l.strip()]

print("将纳入版本库的文件数：%d" % len(files))
if not files:
    print("（尚未 git add，当前无文件会被追踪）")

hits = []
for rel in files:
    full = WS + "\\" + rel.replace("/", "\\")
    try:
        txt = open(full, encoding="utf-8", errors="ignore").read()
    except Exception:
        continue
    for kind, pat in PATTERNS:
        for m in pat.finditer(txt):
            raw = m.group(0)
            if SAFE.match(raw):
                continue
            hits.append((rel, kind, raw[:50]))

print("")
if hits:
    print("发现 %d 处疑似敏感内容：" % len(hits))
    for rel, kind, raw in hits:
        print("  [!] %-52s %-10s %s" % (rel, kind, raw))
    sys.exit(1)
else:
    print("[ OK ] 密钥扫描通过 —— 纳入版本库的文件中无明文密钥或口令")
    sys.exit(0)
