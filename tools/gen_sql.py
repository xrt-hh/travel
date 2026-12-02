#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
由 model.py 生成：
  1. schema.sql       —— 建表 DDL（含索引、唯一约束、外键）
  2. 字段设计说明.md   —— 表字段清单（论文可用）
"""
from collections import OrderedDict
from model import T, ENUMS, RELATIONS

TABLE_COMMENT = {
    "user": "用户表。管理员是唯一全局角色，团主/正式成员/候补均挂在招募上下文上",
    "place": "地点库表。真实景点基础数据，供行程地点项引用以计算跨度",
    "tag": "标签表。主题标签体系，同时是列表页筛选维度来源",
    "recruit_tag": "招募标签关联表。招募与标签多对多",
    "recruit": "招募表。核心业务对象，普通与探索式为两套独立表单",
    "application": "报名申请表。必填申请理由，选填同行偏好补充",
    "member": "成员表。member_role 非 backup 即正式成员，是名额判定唯一依据",
    "waitlist": "候补队列表。按申请时间排序产生 queue_no，含递补确认状态机",
    "trip": "行程表。一团一行，锁定后转只读，解锁仅团主且生成新版本",
    "trip_day": "行程天表。按天编排载体，天数可增删但至少保留 1 天",
    "trip_item": "行程地点项表。item_type 为规则检查输入，start_time/end_time 为编辑锁键来源",
    "trip_version": "行程版本表。只追加，永不 UPDATE、绝不 DELETE",
    "edit_lock": "编辑锁表。双键唯一约束，TTL 5 分钟，过期懒清理",
    "vote": "投票表。成员发起需团主批准，票数截止前不公示",
    "vote_option": "投票候选地点表",
    "vote_ballot": "投票记录表。一人一票，全程留存可审计",
    "checklist_item": "准备清单条目表。认领制与指派制并存，完成不需团主确认",
    "rollback_request": "回滚申请表。成员申请，团主同意或驳回，48 小时过期",
    "transfer_request": "团主转让申请表。须受让人同意，原团主降为普通成员",
    "notification": "通知表。站内通知，覆盖 16 类业务事件",
    "ai_suggestion": "AI 建议表。输出落库，用户确认后才写入业务表",
    "operation_log": "操作日志表。关键操作留痕可审计",
    "fulfillment_record": "履约记录表。按事件自动生成，作为信用参考",
    "favorite": "收藏表。探索式未揭晓的收藏项仍显示脱敏态",
}


# 表级 CHECK 约束（MySQL 8.0.16+ / 9.x 原生支持）
# 把关键业务规则下沉到数据库层，不完全依赖应用层校验
CHECKS = {
    "recruit": [
        ("chk_recruit_date", "`end_date` >= `start_date`"),
        ("chk_recruit_deadline", "`recruit_deadline` <= `start_date`"),
        ("chk_recruit_budget", "`budget_max` >= `budget_min`"),
        ("chk_recruit_quota", "`quota` > 0"),
        ("chk_recruit_backup_hours", "`backup_confirm_hours` BETWEEN 6 AND 72"),
        ("chk_recruit_days", "`days` > 0"),
    ],
    "trip_day": [
        ("chk_day_index", "`day_index` >= 1"),
    ],
    "trip_item": [
        ("chk_item_time", "`end_time` IS NULL OR `start_time` IS NULL OR `end_time` >= `start_time`"),
    ],
    "trip_version": [
        ("chk_version_no", "`version_no` >= 1"),
    ],
    "vote": [
        ("chk_vote_deadline", "`deadline` > `created_at`"),
    ],
    "checklist_item": [],
    "edit_lock": [
        ("chk_lock_expire", "`expire_time` > `lock_time`"),
    ],
    "waitlist": [
        ("chk_waitlist_queue", "`queue_no` >= 1"),
    ],
    "application": [],
    "member": [],
    "user": [],
    "trip": [],
}


def col_ddl(c):
    name, typ, key, null, dflt, desc = c
    s = f"  `{name}` {typ}"
    if null == "N":
        s += " NOT NULL"
    if dflt not in ("", None):
        if dflt == "AUTO_INCREMENT":
            s += " AUTO_INCREMENT"
        elif dflt == "CURRENT_TIMESTAMP":
            s += " DEFAULT CURRENT_TIMESTAMP"
        elif dflt == "CURRENT_TIMESTAMP ON UPDATE":
            s += " DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP"
        elif dflt == "NULL":
            s += " DEFAULT NULL"
        else:
            s += f" DEFAULT {dflt}"
    s += f" COMMENT '{desc}'"
    return s


def gen_sql():
    out = []
    out.append("-- ============================================================")
    out.append("-- 毕业设计数据库建表脚本")
    out.append("-- 课题：基于 SpringBoot+Vue 的主题旅行社交与行程共建平台的设计与实现")
    out.append("-- 数据库：MySQL 9.3.0    字符集：utf8mb4 / utf8mb4_general_ci")
    out.append("-- 说明：由 model.py 单一数据源生成，ER 图与此脚本严格一致")
    out.append("-- ============================================================")
    out.append("")
    out.append("SET NAMES utf8mb4;")
    out.append("SET FOREIGN_KEY_CHECKS = 0;")
    out.append("")
    out.append("CREATE DATABASE IF NOT EXISTS `travel_bishe`")
    out.append("  DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;")
    out.append("USE `travel_bishe`;")
    out.append("")

    fk_defs = []
    for tbl, meta in T.items():
        out.append(f"-- ---------- {tbl}（{meta['cn']}）----------")
        out.append(f"DROP TABLE IF EXISTS `{tbl}`;")
        out.append(f"CREATE TABLE `{tbl}` (")
        # cols[0] 即 id 主键列，已在列表内，此处不再重复插入
        body = [col_ddl(c) for c in meta["cols"]]
        # 索引
        for idx in meta["idx"]:
            body.append(f"  {idx}")
        # 表级 CHECK 约束
        for cname, cond in CHECKS.get(tbl, []):
            body.append(f"  CONSTRAINT `{cname}` CHECK ({cond})")
        body.append("  PRIMARY KEY (`id`)")
        out.append(",\n".join(body))
        out.append(f") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci")
        out.append(f"  COMMENT='{TABLE_COMMENT[tbl]}';")
        out.append("")

    out.append("SET FOREIGN_KEY_CHECKS = 1;")
    out.append("")
    return "\n".join(out)


def gen_field_md():
    out = []
    out.append("# 数据库表结构设计说明")
    out.append("")
    out.append("> 课题：基于 SpringBoot+Vue 的主题旅行社交与行程共建平台的设计与实现")
    out.append("> 本文档由 `model.py` 单一数据源生成，与 `schema.sql`、`毕业设计数据库ER图.drawio` 严格一致。")
    out.append("")
    out.append("## 0. 设计约定")
    out.append("")
    out.append("| 约定 | 说明 |")
    out.append("|---|---|")
    out.append("| 表名 | 小写下划线，单数名词 |")
    out.append("| 主键 | `id`，BIGINT UNSIGNED AUTO_INCREMENT |")
    out.append("| 外键 | `xxx_id`，指向被引用表的主键 |")
    out.append("| 布尔 | TINYINT，0 否 1 是 |")
    out.append("| 枚举 | VARCHAR + 列注释，不使用 MySQL ENUM 类型（便于增改） |")
    out.append("| 金额 | INT，单位为元 |")
    out.append("| 时间 | DATETIME（本地时区）；仅日期用 DATE |")
    out.append("| 逻辑删除 | `deleted` 字段，仅用户类主数据使用 |")
    out.append("| 字符集 | utf8mb4 / utf8mb4_general_ci（不用 MySQL 9 默认的 utf8mb4_0900_ai_ci，避免与 Java 端排序不一致） |")
    out.append("| 引擎 | InnoDB |")
    out.append("")
    out.append(f"**规模**：{len(T)} 张表（任务书列定核心表 17 张 + 本设计支撑表 7 张）、"
               f"{sum(len(v['cols']) for v in T.values())} 个字段、{len(RELATIONS)} 条关系。")
    out.append("")
    out.append("---")
    out.append("")

    groups = OrderedDict(
        [("身份", ["user"]), ("基础数据", ["place", "tag", "recruit_tag"]),
         ("招募", ["recruit"]), ("成员", ["application", "member", "waitlist"]),
         ("行程", ["trip", "trip_day", "trip_item", "trip_version", "edit_lock"]),
         ("协作", ["vote", "vote_option", "vote_ballot", "checklist_item"]),
         ("流程", ["rollback_request", "transfer_request"]),
         ("支撑", ["notification", "ai_suggestion", "operation_log",
                   "fulfillment_record", "favorite"])])
    for gname, tbls in groups.items():
        out.append(f"## {gname}域")
        out.append("")
        for tbl in tbls:
            meta = T[tbl]
            out.append(f"### {tbl}（{meta['cn']}）")
            out.append("")
            out.append(meta["desc"])
            out.append("")
            out.append("| 字段 | 类型 | 键 | 空 | 默认值 | 说明 |")
            out.append("|---|---|---|---|---|---|")
            for name, typ, key, null, dflt, desc in meta["cols"]:
                out.append(f"| `{name}` | {typ} | {key or '—'} | "
                           f"{'否' if null == 'N' else '是'} | {dflt or '—'} | {desc} |")
            if meta["idx"]:
                out.append("")
                out.append("索引与约束：")
                out.append("")
                for idx in meta["idx"]:
                    out.append(f"- `{idx}`")
            out.append("")

    out.append("---")
    out.append("")
    out.append("## 关系清单")
    out.append("")
    out.append("| 源表 | 目标表 | 基数 | 关系 | 外键字段 |")
    out.append("|---|---|---|---|---|")
    for s, d, card, lab, sf, df in RELATIONS:
        out.append(f"| {s} | {d} | {card} | {lab} | `{df}` |")
    out.append("")
    out.append("---")
    out.append("")
    out.append("## 枚举取值")
    out.append("")
    for key, vals in ENUMS.items():
        tbl, col = key.split(".")
        out.append(f"### `{tbl}.{col}`")
        out.append("")
        out.append("| 取值 | 含义 |")
        out.append("|---|---|")
        for k, v in vals.items():
            out.append(f"| `{k}` | {v} |")
        out.append("")
    return "\n".join(out)


if __name__ == "__main__":
    with open("schema.sql", "w", encoding="utf-8") as f:
        f.write(gen_sql())
    print("已生成 schema.sql")
    with open("数据库表结构设计说明.md", "w", encoding="utf-8") as f:
        f.write(gen_field_md())
    print("已生成 数据库表结构设计说明.md")
