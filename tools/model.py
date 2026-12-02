#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
毕业设计数据库模型 —— 单一数据源
本文件是 ER 图、字段设计文档、建表 SQL 的共同来源，避免三者不一致。

命名约定：
  表名小写下划线；主键 id；外键 xxx_id；布尔用 tinyint(0/1)；枚举用 varchar + 注释
  所有业务表带 created_at / updated_at；逻辑删除用 deleted
"""
from collections import OrderedDict

# ---------------------------------------------------------------- 枚举字典
ENUMS = OrderedDict([
    ("user.role",            {"admin": "管理员", "user": "普通用户"}),
    ("user.gender",         {"1": "男", "2": "女", "0": "未填写"}),
    ("user.status",         {"1": "正常", "0": "已禁用"}),
    ("recruit.recruit_type", {"normal": "普通招募", "explore": "探索式招募"}),
    ("recruit.status", OrderedDict([
        ("draft", "草稿"), ("pending", "待审核"), ("recruiting", "招募中"),
        ("waiting", "待成团"), ("formed", "已成团"), ("finished", "已结束"),
        ("failed", "已流团"), ("cancelled", "已取消"),
    ])),
    ("trip.status",         {"not_started": "未开始", "co_building": "共建中",
                             "locked": "已确认锁定", "ongoing": "进行中", "ended": "已结束"}),
    ("member.member_role",  {"owner": "团主", "member": "正式成员", "backup": "候补"}),
    ("member.exit_type",    {"none": "未退出", "volunteer": "主动退出",
                             "approved": "发起人同意退出", "special": "锁定后特批退出"}),
    ("application.status",  {"pending": "待审核", "approved": "已通过", "rejected": "已拒绝",
                             "backup": "候补中", "exited": "已退出", "withdrawn": "已撤回"}),
    ("waitlist.status",     {"waiting": "排队中", "notified": "已通知待确认",
                             "confirmed": "已确认", "expired": "已超时顺延", "promoted": "已递补"}),
    ("vote.status",         {"pending_approval": "待团主批准", "voting": "投票中",
                             "closed": "已截止", "effective": "已生效", "invalid": "已失效"}),
    ("vote.approval_status", {"none": "无需批准", "pending": "待批准",
                              "approved": "已批准", "rejected": "已驳回"}),
    ("vote.tie_rule",       {"invalid": "平票不生效", "owner_decides": "团主直接决定"}),
    ("checklist_item.assign_mode", {"claim": "开放认领", "assign": "指派"}),
    ("checklist_item.status", {"unclaimed": "待认领", "claimed": "已认领", "done": "已完成"}),
    ("trip_item.item_type", {"traffic": "交通", "hotel": "住宿", "meal": "餐饮",
                             "spot": "景点", "other": "其他"}),
    ("trip_item.source",    {"library": "来自地点库", "custom": "自由输入"}),
    ("ai_suggestion.biz_type", {"recruit_copy": "招募文案", "recruit_tag": "标签建议",
                                "trip_check": "行程合理性检查"}),
    ("fulfillment_record.event_type", {"pass": "报名通过", "exit": "退出", "formed": "成团",
                                        "finished": "行程完成", "special_exit": "特批退出"}),
    ("fulfillment_record.result_tag", {"done": "完成", "quit": "中途退出", "breach": "违约退出"}),
    ("notification.notify_type", OrderedDict([
        ("apply_submitted", "报名申请提交"), ("apply_approved", "报名被批准"),
        ("apply_rejected", "报名被拒绝"), ("backup_promoted", "候补递补"),
        ("backup_confirmed", "候补转正"), ("backup_skipped", "候补顺延"),
        ("member_quit", "成员退出"), ("seat_vacated", "空缺产生"),
        ("destination_revealed", "目的地揭晓"), ("trip_updated", "行程版本变更"),
        ("vote_started", "投票发起"), ("vote_closing", "投票即将截止"),
        ("vote_result", "投票结果"), ("checklist_claimed", "清单条目被认领"),
        ("checklist_due", "清单即将到期"), ("checklist_overdue", "清单已到期"),
    ])),
])

# ---------------------------------------------------------------- 表定义
# 每张表：中文名、说明、字段列表、索引
# 字段： (列名, 类型, 键, 空, 默认, 说明)
T = OrderedDict()

T["user"] = dict(
    cn="用户", group="身份",
    desc="系统主体。管理员是唯一的全局角色，其余身份（团主/正式成员/候补）均挂在招募上下文上。",
    cols=[
        ("id",          "BIGINT UNSIGNED", "PK", "N", "AUTO_INCREMENT", "主键"),
        ("phone",       "VARCHAR(20)",  "UK", "N", "", "手机号，主标识，登录账号"),
        ("email",       "VARCHAR(64)",  "IDX", "Y", "", "邮箱，用于验证与找回密码"),
        ("password",    "VARCHAR(64)",  "",    "N", "", "密码哈希（BCrypt）"),
        ("nickname",    "VARCHAR(32)",  "",    "N", "", "昵称，展示用"),
        ("avatar",      "VARCHAR(255)", "",    "Y", "", "头像地址"),
        ("gender",      "TINYINT",      "",    "Y", "0", "性别：1男 2女 0未填"),
        ("age_range",   "VARCHAR(16)",  "",    "Y", "", "年龄段，如 20-25"),
        ("city",        "VARCHAR(32)",  "",    "Y", "", "常驻城市"),
        ("interest_tags", "JSON",        "",    "Y", "NULL", "兴趣主题标签列表"),
        ("role",        "VARCHAR(16)",  "",    "N", "'user'", "全局角色：admin / user"),
        ("email_verified", "TINYINT",   "",    "N", "0", "邮箱是否已验证：0否 1是"),
        ("status",      "TINYINT",      "",    "N", "1", "账号状态：1正常 0禁用"),
        ("created_at",  "DATETIME",     "",    "N", "CURRENT_TIMESTAMP", "创建时间"),
        ("updated_at",  "DATETIME",     "",    "N", "CURRENT_TIMESTAMP ON UPDATE", "更新时间"),
        ("deleted",     "TINYINT",      "",    "N", "0", "逻辑删除：0正常 1已删"),
    ],
    idx=["KEY idx_user_email (email)", "KEY idx_user_city (city)"],
)

T["place"] = dict(
    cn="地点库", group="基础数据",
    desc="真实景点基础数据（全国著名景点 400+ 条）。行程地点项可引用本表以获得经纬度与建议游玩时长，供行程合理性检查计算跨度。",
    cols=[
        ("id",          "BIGINT UNSIGNED", "PK", "N", "AUTO_INCREMENT", "主键"),
        ("name",        "VARCHAR(64)",  "IDX", "N", "", "景点名称"),
        ("city",        "VARCHAR(32)",  "IDX", "N", "", "所属城市"),
        ("province",    "VARCHAR(32)",  "",    "Y", "", "所属省份"),
        ("lng",         "DECIMAL(10,7)", "",   "Y", "NULL", "经度，用于大圆距离计算"),
        ("lat",         "DECIMAL(10,7)", "",   "Y", "NULL", "纬度，用于大圆距离计算"),
        ("place_type",  "VARCHAR(16)",  "IDX", "N", "'spot'", "类型：traffic/hotel/meal/spot/other"),
        ("duration_min","INT",          "",    "Y", "NULL", "建议游玩时长（分钟），用于日程过满检查"),
        ("avg_cost",    "INT",          "",    "Y", "NULL", "人均参考费用（元）"),
        ("description", "VARCHAR(255)", "",    "Y", "", "简介"),
        ("tags",        "VARCHAR(255)", "",    "Y", "", "标签，逗号分隔"),
        ("created_at",  "DATETIME",     "",    "N", "CURRENT_TIMESTAMP", "创建时间"),
        ("updated_at",  "DATETIME",     "",    "N", "CURRENT_TIMESTAMP ON UPDATE", "更新时间"),
    ],
    idx=["KEY idx_place_name (name)", "KEY idx_place_city_type (city, place_type)"],
)

T["tag"] = dict(
    cn="标签", group="基础数据",
    desc="主题标签体系。既是招募发布时的多选标签，也是列表页 6 维度筛选之一的维度来源。",
    cols=[
        ("id",         "BIGINT UNSIGNED", "PK", "N", "AUTO_INCREMENT", "主键"),
        ("name",       "VARCHAR(32)",  "UK", "N", "", "标签名称"),
        ("tag_type",   "VARCHAR(16)",  "",    "N", "'theme'", "分类：theme主题/place类型"),
        ("color",      "VARCHAR(16)",  "",    "Y", "", "展示颜色"),
        ("sort_order", "INT",          "",    "N", "0", "排序权重"),
        ("status",     "TINYINT",      "",    "N", "1", "状态：1启用 0停用"),
        ("created_at", "DATETIME",     "",    "N", "CURRENT_TIMESTAMP", "创建时间"),
    ],
    idx=[],
)

T["recruit_tag"] = dict(
    cn="招募标签关联", group="基础数据",
    desc="招募与标签的多对多关联表。一条招募可挂多个主题标签。",
    cols=[
        ("id",         "BIGINT UNSIGNED", "PK", "N", "AUTO_INCREMENT", "主键"),
        ("recruit_id", "BIGINT UNSIGNED", "FK", "N", "", "招募标识，关联 recruit.id"),
        ("tag_id",     "BIGINT UNSIGNED", "FK", "N", "", "标签标识，关联 tag.id"),
        ("created_at", "DATETIME",     "",    "N", "CURRENT_TIMESTAMP", "创建时间"),
    ],
    idx=["UNIQUE KEY uk_recruit_tag (recruit_id, tag_id)",
         "KEY idx_rt_tag (tag_id)"],
)

T["recruit"] = dict(
    cn="招募", group="招募",
    desc="系统核心业务对象。普通招募与探索式招募为两套独立表单；探索式的目的地、行程草案、封面在揭晓前不可对外可见。",
    cols=[
        ("id",          "BIGINT UNSIGNED", "PK", "N", "AUTO_INCREMENT", "主键"),
        ("owner_id",    "BIGINT UNSIGNED", "FK", "N", "", "团主标识，关联 user.id，可转让"),
        ("recruit_type","VARCHAR(16)",  "IDX", "N", "'normal'", "类型：normal普通/explore探索式"),
        ("title",       "VARCHAR(100)", "",    "N", "", "标题。探索式不得含地名"),
        ("description", "TEXT",         "",    "Y", "", "描述文案"),
        ("cover_url",   "VARCHAR(255)", "",    "Y", "", "封面图。探索式揭晓前不公开"),
        ("destination_id", "BIGINT UNSIGNED", "FK", "Y", "NULL", "目的地，关联 place.id。探索式存于私密区"),
        ("destination_visible", "TINYINT", "", "N", "1", "目的地是否对外可见。探索式未揭晓为 0"),
        ("draft_itinerary", "JSON",    "",    "Y", "NULL", "行程草案快照。探索式未揭晓整体不可见"),
        ("draft_visible", "TINYINT",   "",    "N", "1", "行程草案是否对外可见"),
        ("budget_min",  "INT",         "",    "Y", "NULL", "预算下限（元/人）"),
        ("budget_max",  "INT",         "",    "Y", "NULL", "预算上限（元/人）"),
        ("budget_desc", "VARCHAR(255)", "",   "Y", "", "费用说明：是否含交通住宿、如何分摊"),
        ("days",        "INT",         "",    "Y", "NULL", "天数，与起止日期一致"),
        ("start_date",  "DATE",        "",    "N", "", "出发日期"),
        ("end_date",    "DATE",        "",    "N", "", "结束日期，不早于出发日期"),
        ("recruit_deadline", "DATETIME", "", "N", "", "招募截止时间，早于出发日期"),
        ("quota",       "INT",         "",    "N", "", "名额，正式成员数不得超过此值"),
        ("backup_confirm_hours", "INT", "",  "N", "24", "递补确认时限（小时），取值 6–72"),
        ("status",      "VARCHAR(16)",  "IDX", "N", "'draft'", "招募状态，8 态"),
        ("gender_req",  "VARCHAR(16)",  "",    "Y", "", "同行要求：性别偏好，可空为不限制"),
        ("age_req",     "VARCHAR(16)",  "",    "Y", "", "同行要求：年龄段，可空为不限制"),
        ("fitness_req", "VARCHAR(16)",  "",    "Y", "", "同行要求：体力要求，可空为不限制"),
        ("revealed",    "TINYINT",      "",    "N", "0", "探索式是否已揭晓：0否 1是"),
        ("reveal_time", "DATETIME",     "",    "Y", "NULL", "揭晓时刻"),
        ("reveal_log",  "JSON",         "",    "Y", "NULL", "揭晓日志：操作人与时刻"),
        ("view_count",  "INT",          "",    "N", "0", "浏览次数"),
        ("created_at",  "DATETIME",     "",    "N", "CURRENT_TIMESTAMP", "创建时间"),
        ("updated_at",  "DATETIME",     "",    "N", "CURRENT_TIMESTAMP ON UPDATE", "更新时间"),
        ("deleted",     "TINYINT",      "",    "N", "0", "逻辑删除：0正常 1已删"),
    ],
    idx=["KEY idx_recruit_owner (owner_id)",
         "KEY idx_recruit_status_deadline (status, recruit_deadline)",
         "KEY idx_recruit_type_status (recruit_type, status)",
         "KEY idx_recruit_start (start_date)"],
)

T["application"] = dict(
    cn="报名申请", group="成员",
    desc="报名记录。必填申请理由，选填同行偏好补充。审批通过时若名额已满则置为候补中并进入候补队列。",
    cols=[
        ("id",          "BIGINT UNSIGNED", "PK", "N", "AUTO_INCREMENT", "主键"),
        ("recruit_id",  "BIGINT UNSIGNED", "FK", "N", "", "招募标识，关联 recruit.id"),
        ("user_id",     "BIGINT UNSIGNED", "FK", "N", "", "申请人标识，关联 user.id"),
        ("reason",      "VARCHAR(500)", "",    "N", "", "申请理由（必填，50 字内）"),
        ("extra_pref",  "VARCHAR(255)", "",    "Y", "", "同行偏好补充（选填）"),
        ("status",      "VARCHAR(16)",  "IDX", "N", "'pending'", "申请状态，6 态"),
        ("decided_at",  "DATETIME",     "",    "Y", "NULL", "审批时刻"),
        ("decided_by",  "BIGINT UNSIGNED", "FK", "Y", "NULL", "审批人，关联 user.id"),
        ("reject_reason","VARCHAR(255)", "",   "Y", "", "拒绝理由，随通知发给申请人"),
        ("created_at",  "DATETIME",     "",    "N", "CURRENT_TIMESTAMP", "申请时间"),
        ("updated_at",  "DATETIME",     "",    "N", "CURRENT_TIMESTAMP ON UPDATE", "更新时间"),
    ],
    idx=["UNIQUE KEY uk_app_recruit_user (recruit_id, user_id)",
         "KEY idx_app_status (recruit_id, status)"],
)

T["member"] = dict(
    cn="成员", group="成员",
    desc="正式成员与候补的统一载体。member_role != 'backup' 即为正式成员，是名额判定（正式成员数不超过 quota）的唯一依据。",
    cols=[
        ("id",          "BIGINT UNSIGNED", "PK", "N", "AUTO_INCREMENT", "主键"),
        ("recruit_id",  "BIGINT UNSIGNED", "FK", "N", "", "招募标识，关联 recruit.id"),
        ("user_id",     "BIGINT UNSIGNED", "FK", "N", "", "成员标识，关联 user.id"),
        ("member_role", "VARCHAR(16)",  "IDX", "N", "'member'", "成员角色：owner团主/member正式成员/backup候补"),
        ("joined_at",   "DATETIME",     "",    "N", "CURRENT_TIMESTAMP", "加入时间"),
        ("left_at",     "DATETIME",     "",    "Y", "NULL", "退出时间"),
        ("exit_type",   "VARCHAR(16)",  "",    "N", "'none'", "退出类型，4 态"),
        ("left_reason", "VARCHAR(255)", "",    "Y", "", "退出原因。按 exit_type 决定是否公开"),
        ("created_at",  "DATETIME",     "",    "N", "CURRENT_TIMESTAMP", "创建时间"),
        ("updated_at",  "DATETIME",     "",    "N", "CURRENT_TIMESTAMP ON UPDATE", "更新时间"),
    ],
    idx=["UNIQUE KEY uk_member_recruit_user (recruit_id, user_id)",
         "KEY idx_member_recruit_role (recruit_id, member_role)"],
)

T["waitlist"] = dict(
    cn="候补队列", group="成员",
    desc="候补排序与递补状态机。按申请时间排序产生 queue_no；名额释放时通知队首，在 backup_confirm_hours 内未确认则顺延下一位。",
    cols=[
        ("id",           "BIGINT UNSIGNED", "PK", "N", "AUTO_INCREMENT", "主键"),
        ("recruit_id",   "BIGINT UNSIGNED", "FK", "N", "", "招募标识，关联 recruit.id"),
        ("user_id",      "BIGINT UNSIGNED", "FK", "N", "", "候补用户标识，关联 user.id"),
        ("application_id","BIGINT UNSIGNED", "FK", "N", "", "对应申请记录，关联 application.id"),
        ("queue_no",     "INT",          "",    "N", "", "候补顺位，按申请时间升序分配"),
        ("status",       "VARCHAR(16)",  "IDX", "N", "'waiting'", "候补状态，5 态"),
        ("notify_time",  "DATETIME",     "",    "Y", "NULL", "递补通知发出时刻"),
        ("expire_time",  "DATETIME",     "",    "Y", "NULL", "确认截止时刻"),
        ("confirmed_at", "DATETIME",     "",    "Y", "NULL", "确认时刻"),
        ("created_at",   "DATETIME",     "",    "N", "CURRENT_TIMESTAMP", "入队时间"),
        ("updated_at",   "DATETIME",     "",    "N", "CURRENT_TIMESTAMP ON UPDATE", "更新时间"),
    ],
    idx=["UNIQUE KEY uk_waitlist_recruit_user (recruit_id, user_id)",
         "KEY idx_waitlist_queue (recruit_id, status, queue_no)"],
)

T["trip"] = dict(
    cn="行程", group="行程",
    desc="成团时创建。草案成为初始版本，或只建空的按天结构。锁定后转只读，解锁仅团主操作并生成新版本。",
    cols=[
        ("id",           "BIGINT UNSIGNED", "PK", "N", "AUTO_INCREMENT", "主键"),
        ("recruit_id",   "BIGINT UNSIGNED", "UK", "N", "", "来源招募标识，关联 recruit.id，一团一行"),
        ("title",        "VARCHAR(100)", "",    "N", "", "行程标题"),
        ("status",       "VARCHAR(16)",  "IDX", "N", "'not_started'", "行程状态，5 态"),
        ("version_seq",  "INT",          "",    "N", "0", "当前版本号，每次保存递增"),
        ("current_version_id", "BIGINT UNSIGNED", "FK", "Y", "NULL", "当前版本，关联 trip_version.id"),
        ("locked_at",    "DATETIME",     "",    "Y", "NULL", "锁定时刻"),
        ("locked_by",    "BIGINT UNSIGNED", "FK", "Y", "NULL", "锁定操作人，关联 user.id"),
        ("started_at",   "DATETIME",     "",    "Y", "NULL", "开始时刻"),
        ("ended_at",     "DATETIME",     "",    "Y", "NULL", "结束时刻"),
        ("created_at",   "DATETIME",     "",    "N", "CURRENT_TIMESTAMP", "创建时间"),
        ("updated_at",   "DATETIME",     "",    "N", "CURRENT_TIMESTAMP ON UPDATE", "更新时间"),
    ],
    idx=[],
)

T["trip_day"] = dict(
    cn="行程天", group="行程",
    desc="按天编排的载体。天数可增删但至少保留 1 天。",
    cols=[
        ("id",         "BIGINT UNSIGNED", "PK", "N", "AUTO_INCREMENT", "主键"),
        ("trip_id",    "BIGINT UNSIGNED", "FK", "N", "", "行程标识，关联 trip.id"),
        ("day_index",  "INT",          "",    "N", "", "第几天，从 1 起"),
        ("title",      "VARCHAR(64)",  "",    "Y", "", "当天标题，如 Day1 桂林市区"),
        ("remark",     "VARCHAR(255)", "",    "Y", "", "当天备注"),
        ("sort_order", "INT",          "",    "N", "0", "排序"),
        ("created_at", "DATETIME",     "",    "N", "CURRENT_TIMESTAMP", "创建时间"),
        ("updated_at", "DATETIME",     "",    "N", "CURRENT_TIMESTAMP ON UPDATE", "更新时间"),
    ],
    idx=["UNIQUE KEY uk_day_trip_index (trip_id, day_index)"],
)

T["trip_item"] = dict(
    cn="行程地点项", group="行程",
    desc="行程中的一个地点。item_type 是行程合理性检查的规则输入，start_time/end_time 是编辑锁时段键的来源。",
    cols=[
        ("id",         "BIGINT UNSIGNED", "PK", "N", "AUTO_INCREMENT", "主键"),
        ("trip_id",    "BIGINT UNSIGNED", "FK", "N", "", "行程标识，关联 trip.id"),
        ("day_id",     "BIGINT UNSIGNED", "FK", "N", "", "所属天标识，关联 trip_day.id"),
        ("place_id",   "BIGINT UNSIGNED", "FK", "Y", "NULL", "关联地点库。为空表示自由输入，无法参与跨度检查"),
        ("name",       "VARCHAR(100)", "",    "N", "", "地点名称"),
        ("item_type",  "VARCHAR(16)",  "IDX", "N", "'other'", "类型：traffic/hotel/meal/spot/other"),
        ("start_time", "TIME",         "",    "Y", "NULL", "开始时间，与 end_time 共同构成编辑锁时段键"),
        ("end_time",   "TIME",         "",    "Y", "NULL", "结束时间，不早于 start_time"),
        ("remark",     "VARCHAR(255)", "",    "Y", "", "备注：门票、注意事项"),
        ("cost",       "INT",          "",    "Y", "NULL", "预估费用（元）"),
        ("sort_order", "INT",          "",    "N", "0", "当日内排序，由拖拽维护"),
        ("source",     "VARCHAR(16)",  "",    "N", "'custom'", "来源：library地点库/custom自由输入"),
        ("created_at", "DATETIME",     "",    "N", "CURRENT_TIMESTAMP", "创建时间"),
        ("updated_at", "DATETIME",     "",    "N", "CURRENT_TIMESTAMP ON UPDATE", "更新时间"),
    ],
    idx=["KEY idx_item_day (day_id, sort_order)", "KEY idx_item_trip (trip_id)"],
)

T["trip_version"] = dict(
    cn="行程版本", group="行程",
    desc="只追加的版本快照表。永不 UPDATE、绝不 DELETE。回滚以旧版本生成新版本，历史一条不少。",
    cols=[
        ("id",            "BIGINT UNSIGNED", "PK", "N", "AUTO_INCREMENT", "主键"),
        ("trip_id",       "BIGINT UNSIGNED", "FK", "N", "", "行程标识，关联 trip.id"),
        ("version_no",    "INT",          "",    "N", "", "版本号，自 1 起递增"),
        ("snapshot",      "JSON",         "",    "N", "", "整份行程快照：天数与地点项"),
        ("editor_id",     "BIGINT UNSIGNED", "FK", "N", "", "编辑人标识，关联 user.id"),
        ("editor_name",   "VARCHAR(32)",  "",    "N", "", "编辑人昵称，冗余留痕"),
        ("change_summary","VARCHAR(255)", "",    "Y", "", "变更摘要，一句话"),
        ("change_detail", "JSON",         "",    "Y", "NULL", "改动条目清单：新增/修改/删除，供并排对比"),
        ("rollback_from", "INT",          "",    "Y", "NULL", "若本版本由回滚生成，指向被回滚的源版本号"),
        ("created_at",    "DATETIME",     "",    "N", "CURRENT_TIMESTAMP", "保存时刻"),
    ],
    idx=["UNIQUE KEY uk_ver_trip_no (trip_id, version_no)"],
)

T["edit_lock"] = dict(
    cn="编辑锁", group="行程",
    desc="双键编辑锁：同一 (trip_id, day_id, time_slot) 只允许一条有效锁。TTL 5 分钟，前端每 30 秒心跳续期。过期采用读取时判断加抢锁时顺手清理，不依赖定时任务。",
    cols=[
        ("id",          "BIGINT UNSIGNED", "PK", "N", "AUTO_INCREMENT", "主键"),
        ("trip_id",     "BIGINT UNSIGNED", "FK", "N", "", "行程标识，关联 trip.id"),
        ("day_id",      "BIGINT UNSIGNED", "FK", "N", "", "天标识，关联 trip_day.id"),
        ("time_slot",   "VARCHAR(16)",  "",    "N", "", "时段键，如 09:00-11:00"),
        ("user_id",     "BIGINT UNSIGNED", "FK", "N", "", "持锁者标识，关联 user.id"),
        ("lock_time",   "DATETIME",     "",    "N", "CURRENT_TIMESTAMP", "加锁时刻"),
        ("expire_time", "DATETIME",     "",    "N", "", "过期时刻，锁时间加 5 分钟"),
        ("created_at",  "DATETIME",     "",    "N", "CURRENT_TIMESTAMP", "创建时间"),
        ("updated_at",  "DATETIME",     "",    "N", "CURRENT_TIMESTAMP ON UPDATE", "更新时间"),
    ],
    idx=["UNIQUE KEY uk_lock_slot (trip_id, day_id, time_slot)",
         "KEY idx_lock_user (user_id)"],
)

T["vote"] = dict(
    cn="投票", group="协作",
    desc="争议地点投票。团主或正式成员均可发起，成员发起需团主批准。投票期间只公示已投人数，各选项票数截止后揭晓。",
    cols=[
        ("id",              "BIGINT UNSIGNED", "PK", "N", "AUTO_INCREMENT", "主键"),
        ("trip_id",         "BIGINT UNSIGNED", "FK", "N", "", "行程标识，关联 trip.id"),
        ("day_id",          "BIGINT UNSIGNED", "FK", "N", "", "冲突时段所属天标识，关联 trip_day.id"),
        ("initiator_id",    "BIGINT UNSIGNED", "FK", "N", "", "投票发起人，关联 user.id"),
        ("need_approval",   "TINYINT",      "",    "N", "0", "是否需要团主批准：成员发起为 1"),
        ("approval_status", "VARCHAR(16)",  "",    "N", "'none'", "批准状态，4 态"),
        ("approved_by",     "BIGINT UNSIGNED", "FK", "Y", "NULL", "批准人，关联 user.id"),
        ("approved_at",     "DATETIME",     "",    "Y", "NULL", "批准时刻"),
        ("status",          "VARCHAR(16)",  "IDX", "N", "'voting'", "投票状态，5 态"),
        ("majority_rule",   "VARCHAR(32)",  "",    "N", "'relative_plurality'", "多数规则：相对多数"),
        ("tie_rule",        "VARCHAR(16)",  "",    "N", "'invalid'", "平票规则：不生效/团主直接决定"),
        ("result_option_id","BIGINT UNSIGNED", "FK", "Y", "NULL", "胜出的候选地点，关联 vote_option.id"),
        ("deadline",        "DATETIME",     "",    "N", "", "截止时刻，须晚于发起时刻"),
        ("confirmed_by",    "BIGINT UNSIGNED", "FK", "Y", "NULL", "确认生效人，关联 user.id"),
        ("confirmed_at",    "DATETIME",     "",    "Y", "NULL", "确认生效时刻"),
        ("created_at",      "DATETIME",     "",    "N", "CURRENT_TIMESTAMP", "发起时刻"),
        ("updated_at",      "DATETIME",     "",    "N", "CURRENT_TIMESTAMP ON UPDATE", "更新时间"),
    ],
    idx=["KEY idx_vote_trip (trip_id, status)"],
)

T["vote_option"] = dict(
    cn="投票候选地点", group="协作",
    desc="一次投票的两个以上候选地点，均来自地点库。",
    cols=[
        ("id",         "BIGINT UNSIGNED", "PK", "N", "AUTO_INCREMENT", "主键"),
        ("vote_id",    "BIGINT UNSIGNED", "FK", "N", "", "投票标识，关联 vote.id"),
        ("place_id",   "BIGINT UNSIGNED", "FK", "Y", "NULL", "关联地点库"),
        ("name",       "VARCHAR(100)", "",    "N", "", "候选地点名称"),
        ("remark",     "VARCHAR(255)", "",    "Y", "", "候选说明"),
        ("vote_count", "INT",          "",    "N", "0", "得票数，截止前不对外展示"),
        ("sort_order", "INT",          "",    "N", "0", "展示顺序"),
        ("created_at", "DATETIME",     "",    "N", "CURRENT_TIMESTAMP", "创建时间"),
    ],
    idx=["KEY idx_opt_vote (vote_id)"],
)

T["vote_ballot"] = dict(
    cn="投票记录", group="协作",
    desc="一人一票，投票记录全程留存以备审计。",
    cols=[
        ("id",         "BIGINT UNSIGNED", "PK", "N", "AUTO_INCREMENT", "主键"),
        ("vote_id",    "BIGINT UNSIGNED", "FK", "N", "", "投票标识，关联 vote.id"),
        ("option_id",  "BIGINT UNSIGNED", "FK", "N", "", "所选候选，关联 vote_option.id"),
        ("user_id",    "BIGINT UNSIGNED", "FK", "N", "", "投票人，关联 user.id"),
        ("voted_at",   "DATETIME",     "",    "N", "CURRENT_TIMESTAMP", "投票时刻"),
    ],
    idx=["UNIQUE KEY uk_ballot_vote_user (vote_id, user_id)"],
)

T["checklist_item"] = dict(
    cn="准备清单条目", group="协作",
    desc="行前准备任务。支持开放认领（先到先得）与团主指派两种模式。完成不需团主确认，团主只看进度。",
    cols=[
        ("id",          "BIGINT UNSIGNED", "PK", "N", "AUTO_INCREMENT", "主键"),
        ("trip_id",     "BIGINT UNSIGNED", "FK", "N", "", "行程标识，关联 trip.id"),
        ("name",        "VARCHAR(100)", "",    "N", "", "条目名称，如 租帐篷"),
        ("category",    "VARCHAR(32)",  "",    "Y", "", "分类：装备/证件/药品/其他"),
        ("assign_mode", "VARCHAR(16)",  "IDX", "N", "'claim'", "负责人确定方式：claim认领/assign指派"),
        ("assignee_id", "BIGINT UNSIGNED", "FK", "Y", "NULL", "负责人，关联 user.id。指派制下为指定人"),
        ("status",      "VARCHAR(16)",  "IDX", "N", "'unclaimed'", "状态，3 态"),
        ("deadline",    "DATETIME",     "",    "Y", "NULL", "截止时刻"),
        ("claimed_at",  "DATETIME",     "",    "Y", "NULL", "认领时刻"),
        ("done_at",     "DATETIME",     "",    "Y", "NULL", "完成时刻"),
        ("created_by",  "BIGINT UNSIGNED", "FK", "N", "", "创建人，关联 user.id"),
        ("created_at",  "DATETIME",     "",    "N", "CURRENT_TIMESTAMP", "创建时间"),
        ("updated_at",  "DATETIME",     "",    "N", "CURRENT_TIMESTAMP ON UPDATE", "更新时间"),
    ],
    idx=["KEY idx_check_trip (trip_id, status)", "KEY idx_check_assignee (assignee_id)"],
)

T["rollback_request"] = dict(
    cn="回滚申请", group="流程",
    desc="普通成员申请回滚到指定版本，须团主同意或驳回。申请 48 小时过期。",
    cols=[
        ("id",           "BIGINT UNSIGNED", "PK", "N", "AUTO_INCREMENT", "主键"),
        ("trip_id",      "BIGINT UNSIGNED", "FK", "N", "", "行程标识，关联 trip.id"),
        ("version_id",   "BIGINT UNSIGNED", "FK", "N", "", "目标版本，关联 trip_version.id"),
        ("requester_id", "BIGINT UNSIGNED", "FK", "N", "", "申请人，关联 user.id"),
        ("reason",       "VARCHAR(255)", "",    "N", "", "申请理由"),
        ("status",       "VARCHAR(16)",  "IDX", "N", "'pending'", "状态：pending/approved/rejected"),
        ("decided_by",   "BIGINT UNSIGNED", "FK", "Y", "NULL", "处理人，关联 user.id"),
        ("decided_at",   "DATETIME",     "",    "Y", "NULL", "处理时刻"),
        ("reject_reason","VARCHAR(255)", "",    "Y", "", "驳回理由"),
        ("expire_at",    "DATETIME",     "",    "N", "", "申请过期时刻，发起后 48 小时"),
        ("created_at",   "DATETIME",     "",    "N", "CURRENT_TIMESTAMP", "申请时刻"),
    ],
    idx=["KEY idx_rollback_trip (trip_id, status)"],
)

T["transfer_request"] = dict(
    cn="团主转让申请", group="流程",
    desc="团主将发起人身份转让给正式成员。须被让人同意，原团主降为普通成员但保留编辑权与投票权。",
    cols=[
        ("id",            "BIGINT UNSIGNED", "PK", "N", "AUTO_INCREMENT", "主键"),
        ("recruit_id",    "BIGINT UNSIGNED", "FK", "N", "", "招募标识，关联 recruit.id"),
        ("from_user_id",  "BIGINT UNSIGNED", "FK", "N", "", "转让人，关联 user.id"),
        ("to_user_id",    "BIGINT UNSIGNED", "FK", "N", "", "受让人，关联 user.id"),
        ("status",        "VARCHAR(16)",  "IDX", "N", "'pending'", "状态：pending/accepted/rejected"),
        ("responded_at",  "DATETIME",     "",    "Y", "NULL", "响应时刻"),
        ("created_at",    "DATETIME",     "",    "N", "CURRENT_TIMESTAMP", "发起时刻"),
    ],
    idx=["KEY idx_transfer_recruit (recruit_id, status)"],
)

T["notification"] = dict(
    cn="通知", group="支撑",
    desc="站内通知，覆盖 16 类业务事件。版本变更类折叠为「行程有更新」。",
    cols=[
        ("id",           "BIGINT UNSIGNED", "PK", "N", "AUTO_INCREMENT", "主键"),
        ("user_id",      "BIGINT UNSIGNED", "FK", "N", "", "接收人，关联 user.id"),
        ("notify_type",  "VARCHAR(32)",  "IDX", "N", "", "事件类型，16 态"),
        ("title",        "VARCHAR(100)", "",    "N", "", "标题"),
        ("content",      "VARCHAR(500)", "",    "Y", "", "正文"),
        ("related_type", "VARCHAR(32)",  "",    "Y", "", "关联对象类型，如 recruit/trip/vote"),
        ("related_id",   "BIGINT UNSIGNED", "", "Y", "NULL", "关联对象标识"),
        ("is_read",      "TINYINT",      "",    "N", "0", "是否已读：0否 1是"),
        ("read_at",      "DATETIME",     "",    "Y", "NULL", "已读时刻"),
        ("created_at",   "DATETIME",     "",    "N", "CURRENT_TIMESTAMP", "创建时刻"),
    ],
    idx=["KEY idx_notify_user_read (user_id, is_read, created_at)"],
)

T["ai_suggestion"] = dict(
    cn="AI 建议", group="支撑",
    desc="AI 输出的落库位置。用户确认后才写入业务表，未确认的业务表零变化。调用失败时降级，不阻断核心流程。",
    cols=[
        ("id",          "BIGINT UNSIGNED", "PK", "N", "AUTO_INCREMENT", "主键"),
        ("user_id",     "BIGINT UNSIGNED", "FK", "N", "", "发起用户，关联 user.id"),
        ("biz_type",    "VARCHAR(32)",  "IDX", "N", "", "业务类型，3 态"),
        ("biz_id",      "BIGINT UNSIGNED", "",  "Y", "NULL", "关联业务对象标识"),
        ("content",     "JSON",         "",    "N", "", "建议内容，如 3 个风格候选"),
        ("adopted",     "TINYINT",      "",    "N", "0", "是否已被用户采用：0否 1是"),
        ("adopted_at",  "DATETIME",     "",    "Y", "NULL", "采用时刻"),
        ("created_at",  "DATETIME",     "",    "N", "CURRENT_TIMESTAMP", "生成时刻"),
    ],
    idx=["KEY idx_ai_user_biz (user_id, biz_type)"],
)

T["operation_log"] = dict(
    cn="操作日志", group="支撑",
    desc="关键操作留痕，含揭晓、回滚、投票确认等需审计的动作。",
    cols=[
        ("id",          "BIGINT UNSIGNED", "PK", "N", "AUTO_INCREMENT", "主键"),
        ("user_id",     "BIGINT UNSIGNED", "FK", "Y", "NULL", "操作人，关联 user.id"),
        ("action",      "VARCHAR(64)",  "IDX", "N", "", "操作标识，如 RECRUIT_REVEAL"),
        ("target_type", "VARCHAR(32)",  "",    "Y", "", "对象类型"),
        ("target_id",   "BIGINT UNSIGNED", "", "Y", "NULL", "对象标识"),
        ("detail",      "JSON",         "",    "Y", "NULL", "操作明细"),
        ("ip",          "VARCHAR(45)",  "",    "Y", "", "来源 IP"),
        ("created_at",  "DATETIME",     "",    "N", "CURRENT_TIMESTAMP", "操作时刻"),
    ],
    idx=["KEY idx_log_target (target_type, target_id)"],
)

T["fulfillment_record"] = dict(
    cn="履约记录", group="支撑",
    desc="按事件自动生成，作为信用参考。remark 仅团主可见；信用以事实描述呈现，不折算为积分。",
    cols=[
        ("id",            "BIGINT UNSIGNED", "PK", "N", "AUTO_INCREMENT", "主键"),
        ("user_id",       "BIGINT UNSIGNED", "FK", "N", "", "当事人，关联 user.id"),
        ("recruit_id",    "BIGINT UNSIGNED", "FK", "N", "", "关联招募，关联 recruit.id"),
        ("event_type",    "VARCHAR(16)",  "IDX", "N", "", "事件类型，5 态"),
        ("result_tag",    "VARCHAR(16)",  "",    "N", "", "结果标记，3 态"),
        ("remark",        "VARCHAR(255)", "",    "Y", "", "备注，仅团主可见"),
        ("occurred_at",   "DATETIME",     "",    "N", "CURRENT_TIMESTAMP", "发生时刻"),
        ("created_at",    "DATETIME",     "",    "N", "CURRENT_TIMESTAMP", "创建时间"),
    ],
    idx=["KEY idx_fr_user (user_id, recruit_id)", "KEY idx_fr_recruit (recruit_id)"],
)

T["favorite"] = dict(
    cn="收藏", group="支撑",
    desc="用户收藏的招募。探索式未揭晓的收藏项仍显示脱敏态。",
    cols=[
        ("id",         "BIGINT UNSIGNED", "PK", "N", "AUTO_INCREMENT", "主键"),
        ("user_id",    "BIGINT UNSIGNED", "FK", "N", "", "用户标识，关联 user.id"),
        ("recruit_id", "BIGINT UNSIGNED", "FK", "N", "", "招募标识，关联 recruit.id"),
        ("created_at", "DATETIME",     "",    "N", "CURRENT_TIMESTAMP", "收藏时间"),
    ],
    idx=["UNIQUE KEY uk_fav_user_recruit (user_id, recruit_id)",
         "KEY idx_fav_recruit (recruit_id)"],
)

# ---------------------------------------------------------------- 关系
# (源表, 目标表, 基数, 标签, 源字段, 目标字段)
RELATIONS = [
    ("user",        "recruit",        "1:N",  "发布",      "id", "owner_id"),
    ("user",        "application",    "1:N",  "提交报名",  "id", "user_id"),
    ("user",        "member",         "1:N",  "加入",      "id", "user_id"),
    ("user",        "notification",   "1:N",  "接收",      "id", "user_id"),
    ("user",        "favorite",       "1:N",  "收藏",      "id", "user_id"),
    ("user",        "fulfillment_record", "1:N", "产生",  "id", "user_id"),
    ("user",        "ai_suggestion",  "1:N",  "发起",      "id", "user_id"),
    ("user",        "vote",           "1:N",  "发起投票",  "id", "initiator_id"),
    ("user",        "vote_ballot",    "1:N",  "投票",      "id", "user_id"),
    ("user",        "edit_lock",      "1:N",  "持锁",      "id", "user_id"),
    ("user",        "checklist_item", "1:N",  "认领",      "id", "assignee_id"),

    ("recruit",     "recruit_tag",    "1:N",  "挂标签",    "id", "recruit_id"),
    ("tag",         "recruit_tag",    "1:N",  "被引用",    "id", "tag_id"),
    ("recruit",     "application",    "1:N",  "收到申请",  "id", "recruit_id"),
    ("recruit",     "member",         "1:N",  "拥有成员",  "id", "recruit_id"),
    ("recruit",     "waitlist",       "1:N",  "候补队列",  "id", "recruit_id"),
    ("recruit",     "trip",           "1:1",  "成团生成",  "id", "recruit_id"),
    ("recruit",     "favorite",       "1:N",  "被收藏",    "id", "recruit_id"),
    ("recruit",     "transfer_request", "1:N", "转让申请", "id", "recruit_id"),
    ("recruit",     "fulfillment_record", "1:N", "履约来源", "id", "recruit_id"),

    ("place",       "recruit",        "1:N",  "目的地",    "id", "destination_id"),
    ("place",       "trip_item",      "1:N",  "被引用",    "id", "place_id"),
    ("place",       "vote_option",    "1:N",  "候选来源",  "id", "place_id"),

    ("application", "waitlist",       "1:1",  "进入候补",  "id", "application_id"),
    ("application", "member",         "1:1",  "转为成员",  "id", "user_id"),

    ("trip",        "trip_day",       "1:N",  "按天编排",  "id", "trip_id"),
    ("trip",        "trip_item",      "1:N",  "包含地点",  "id", "trip_id"),
    ("trip",        "trip_version",   "1:N",  "版本历史",  "id", "trip_id"),
    ("trip",        "edit_lock",      "1:N",  "编辑锁",    "id", "trip_id"),
    ("trip",        "vote",           "1:N",  "争议投票",  "id", "trip_id"),
    ("trip",        "checklist_item", "1:N",  "准备清单",  "id", "trip_id"),
    ("trip",        "rollback_request", "1:N", "回滚申请", "id", "trip_id"),

    ("trip_day",    "trip_item",      "1:N",  "包含地点",  "id", "day_id"),
    ("trip_day",    "edit_lock",      "1:N",  "锁定粒度",  "id", "day_id"),
    ("trip_day",    "vote",           "1:N",  "冲突时段",  "id", "day_id"),

    ("vote",        "vote_option",    "1:N",  "候选地点",  "id", "vote_id"),
    ("vote",        "vote_ballot",    "1:N",  "选票",      "id", "vote_id"),
    ("vote_option","vote_ballot",    "1:N",  "得票",      "id", "option_id"),

    ("trip_version","rollback_request", "1:N", "被回滚到", "id", "version_id"),
]

# 分域（用于分图）
DOMAINS = OrderedDict([
    ("核心业务", ["user", "recruit", "application", "member", "waitlist", "trip"]),
    ("行程协作", ["trip_day", "trip_item", "trip_version", "edit_lock", "vote",
                  "vote_option", "vote_ballot", "checklist_item"]),
    ("基础与支撑", ["place", "tag", "recruit_tag", "notification", "ai_suggestion",
                   "operation_log", "fulfillment_record", "favorite",
                   "rollback_request", "transfer_request"]),
])

if __name__ == "__main__":
    print(f"表总数: {len(T)}")
    core = ["user","recruit","tag","application","member","waitlist","trip","trip_day",
            "trip_item","trip_version","edit_lock","vote","checklist_item","notification",
            "ai_suggestion","operation_log","fulfillment_record"]
    extra = [t for t in T if t not in core]
    print(f"任务书核心表: {len(core)}   支撑表: {len(extra)} -> {extra}")
    print(f"关系数: {len(RELATIONS)}")
    cols = sum(len(v['cols']) for v in T.values())
    print(f"字段总数: {cols}")
