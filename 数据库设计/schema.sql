-- ============================================================
-- 毕业设计数据库建表脚本
-- 课题：基于 SpringBoot+Vue 的主题旅行社交与行程共建平台的设计与实现
-- 数据库：MySQL 9.3.0    字符集：utf8mb4 / utf8mb4_general_ci
-- 说明：由 model.py 单一数据源生成，ER 图与此脚本严格一致
-- ============================================================

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

CREATE DATABASE IF NOT EXISTS `travel_bishe`
  DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE `travel_bishe`;

-- ---------- user（用户）----------
DROP TABLE IF EXISTS `user`;
CREATE TABLE `user` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `phone` VARCHAR(20) NOT NULL COMMENT '手机号，主标识，登录账号',
  `email` VARCHAR(64) COMMENT '邮箱，用于验证与找回密码',
  `password` VARCHAR(64) NOT NULL COMMENT '密码哈希（BCrypt）',
  `nickname` VARCHAR(32) NOT NULL COMMENT '昵称，展示用',
  `avatar` VARCHAR(255) COMMENT '头像地址',
  `gender` TINYINT DEFAULT 0 COMMENT '性别：1男 2女 0未填',
  `age_range` VARCHAR(16) COMMENT '年龄段，如 20-25',
  `city` VARCHAR(32) COMMENT '常驻城市',
  `interest_tags` JSON DEFAULT NULL COMMENT '兴趣主题标签列表',
  `role` VARCHAR(16) NOT NULL DEFAULT 'user' COMMENT '全局角色：admin / user',
  `email_verified` TINYINT NOT NULL DEFAULT 0 COMMENT '邮箱是否已验证：0否 1是',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '账号状态：1正常 0禁用',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0正常 1已删',
  KEY idx_user_email (email),
  KEY idx_user_city (city),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
  COMMENT='用户表。管理员是唯一全局角色，团主/正式成员/候补均挂在招募上下文上';

-- ---------- place（地点库）----------
DROP TABLE IF EXISTS `place`;
CREATE TABLE `place` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `name` VARCHAR(64) NOT NULL COMMENT '景点名称',
  `city` VARCHAR(32) NOT NULL COMMENT '所属城市',
  `province` VARCHAR(32) COMMENT '所属省份',
  `lng` DECIMAL(10,7) DEFAULT NULL COMMENT '经度，用于大圆距离计算',
  `lat` DECIMAL(10,7) DEFAULT NULL COMMENT '纬度，用于大圆距离计算',
  `place_type` VARCHAR(16) NOT NULL DEFAULT 'spot' COMMENT '类型：traffic/hotel/meal/spot/other',
  `duration_min` INT DEFAULT NULL COMMENT '建议游玩时长（分钟），用于日程过满检查',
  `avg_cost` INT DEFAULT NULL COMMENT '人均参考费用（元）',
  `description` VARCHAR(255) COMMENT '简介',
  `tags` VARCHAR(255) COMMENT '标签，逗号分隔',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  KEY idx_place_name (name),
  KEY idx_place_city_type (city, place_type),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
  COMMENT='地点库表。真实景点基础数据，供行程地点项引用以计算跨度';

-- ---------- tag（标签）----------
DROP TABLE IF EXISTS `tag`;
CREATE TABLE `tag` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `name` VARCHAR(32) NOT NULL COMMENT '标签名称',
  `tag_type` VARCHAR(16) NOT NULL DEFAULT 'theme' COMMENT '分类：theme主题/place类型',
  `color` VARCHAR(16) COMMENT '展示颜色',
  `sort_order` INT NOT NULL DEFAULT 0 COMMENT '排序权重',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态：1启用 0停用',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
  COMMENT='标签表。主题标签体系，同时是列表页筛选维度来源';

-- ---------- recruit_tag（招募标签关联）----------
DROP TABLE IF EXISTS `recruit_tag`;
CREATE TABLE `recruit_tag` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `recruit_id` BIGINT UNSIGNED NOT NULL COMMENT '招募标识，关联 recruit.id',
  `tag_id` BIGINT UNSIGNED NOT NULL COMMENT '标签标识，关联 tag.id',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  UNIQUE KEY uk_recruit_tag (recruit_id, tag_id),
  KEY idx_rt_tag (tag_id),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
  COMMENT='招募标签关联表。招募与标签多对多';

-- ---------- recruit（招募）----------
DROP TABLE IF EXISTS `recruit`;
CREATE TABLE `recruit` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `owner_id` BIGINT UNSIGNED NOT NULL COMMENT '团主标识，关联 user.id，可转让',
  `recruit_type` VARCHAR(16) NOT NULL DEFAULT 'normal' COMMENT '类型：normal普通/explore探索式',
  `title` VARCHAR(100) NOT NULL COMMENT '标题。探索式不得含地名',
  `description` TEXT COMMENT '描述文案',
  `cover_url` VARCHAR(255) COMMENT '封面图。探索式揭晓前不公开',
  `destination_id` BIGINT UNSIGNED DEFAULT NULL COMMENT '目的地，关联 place.id。探索式存于私密区',
  `destination_visible` TINYINT NOT NULL DEFAULT 1 COMMENT '目的地是否对外可见。探索式未揭晓为 0',
  `draft_itinerary` JSON DEFAULT NULL COMMENT '行程草案快照。探索式未揭晓整体不可见',
  `draft_visible` TINYINT NOT NULL DEFAULT 1 COMMENT '行程草案是否对外可见',
  `budget_min` INT DEFAULT NULL COMMENT '预算下限（元/人）',
  `budget_max` INT DEFAULT NULL COMMENT '预算上限（元/人）',
  `budget_desc` VARCHAR(255) COMMENT '费用说明：是否含交通住宿、如何分摊',
  `days` INT DEFAULT NULL COMMENT '天数，与起止日期一致',
  `start_date` DATE NOT NULL COMMENT '出发日期',
  `end_date` DATE NOT NULL COMMENT '结束日期，不早于出发日期',
  `recruit_deadline` DATETIME NOT NULL COMMENT '招募截止时间，早于出发日期',
  `quota` INT NOT NULL COMMENT '名额，正式成员数不得超过此值',
  `backup_confirm_hours` INT NOT NULL DEFAULT 24 COMMENT '递补确认时限（小时），取值 6–72',
  `status` VARCHAR(16) NOT NULL DEFAULT 'draft' COMMENT '招募状态，8 态',
  `reject_reason` VARCHAR(255) DEFAULT NULL COMMENT '审核驳回理由，团主修改重提时清空',
  `gender_req` VARCHAR(16) COMMENT '同行要求：性别偏好，可空为不限制',
  `age_req` VARCHAR(16) COMMENT '同行要求：年龄段，可空为不限制',
  `fitness_req` VARCHAR(16) COMMENT '同行要求：体力要求，可空为不限制',
  `revealed` TINYINT NOT NULL DEFAULT 0 COMMENT '探索式是否已揭晓：0否 1是',
  `reveal_time` DATETIME DEFAULT NULL COMMENT '揭晓时刻',
  `reveal_log` JSON DEFAULT NULL COMMENT '揭晓日志：操作人与时刻',
  `view_count` INT NOT NULL DEFAULT 0 COMMENT '浏览次数',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0正常 1已删',
  KEY idx_recruit_owner (owner_id),
  KEY idx_recruit_status_deadline (status, recruit_deadline),
  KEY idx_recruit_type_status (recruit_type, status),
  KEY idx_recruit_start (start_date),
  CONSTRAINT `chk_recruit_date` CHECK (`end_date` >= `start_date`),
  CONSTRAINT `chk_recruit_deadline` CHECK (`recruit_deadline` <= `start_date`),
  CONSTRAINT `chk_recruit_budget` CHECK (`budget_max` >= `budget_min`),
  CONSTRAINT `chk_recruit_quota` CHECK (`quota` > 0),
  CONSTRAINT `chk_recruit_backup_hours` CHECK (`backup_confirm_hours` BETWEEN 6 AND 72),
  CONSTRAINT `chk_recruit_days` CHECK (`days` > 0),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
  COMMENT='招募表。核心业务对象，普通与探索式为两套独立表单';

-- ---------- application（报名申请）----------
DROP TABLE IF EXISTS `application`;
CREATE TABLE `application` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `recruit_id` BIGINT UNSIGNED NOT NULL COMMENT '招募标识，关联 recruit.id',
  `user_id` BIGINT UNSIGNED NOT NULL COMMENT '申请人标识，关联 user.id',
  `reason` VARCHAR(500) NOT NULL COMMENT '申请理由（必填，50 字内）',
  `extra_pref` VARCHAR(255) COMMENT '同行偏好补充（选填）',
  `status` VARCHAR(16) NOT NULL DEFAULT 'pending' COMMENT '申请状态，6 态',
  `decided_at` DATETIME DEFAULT NULL COMMENT '审批时刻',
  `decided_by` BIGINT UNSIGNED DEFAULT NULL COMMENT '审批人，关联 user.id',
  `reject_reason` VARCHAR(255) COMMENT '拒绝理由，随通知发给申请人',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '申请时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  UNIQUE KEY uk_app_recruit_user (recruit_id, user_id),
  KEY idx_app_status (recruit_id, status),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
  COMMENT='报名申请表。必填申请理由，选填同行偏好补充';

-- ---------- member（成员）----------
DROP TABLE IF EXISTS `member`;
CREATE TABLE `member` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `recruit_id` BIGINT UNSIGNED NOT NULL COMMENT '招募标识，关联 recruit.id',
  `user_id` BIGINT UNSIGNED NOT NULL COMMENT '成员标识，关联 user.id',
  `member_role` VARCHAR(16) NOT NULL DEFAULT 'member' COMMENT '成员角色：owner团主/member正式成员/backup候补',
  `joined_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '加入时间',
  `left_at` DATETIME DEFAULT NULL COMMENT '退出时间',
  `exit_type` VARCHAR(16) NOT NULL DEFAULT 'none' COMMENT '退出类型，4 态',
  `left_reason` VARCHAR(255) COMMENT '退出原因。按 exit_type 决定是否公开',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  UNIQUE KEY uk_member_recruit_user (recruit_id, user_id),
  KEY idx_member_recruit_role (recruit_id, member_role),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
  COMMENT='成员表。member_role 非 backup 即正式成员，是名额判定唯一依据';

-- ---------- waitlist（候补队列）----------
DROP TABLE IF EXISTS `waitlist`;
CREATE TABLE `waitlist` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `recruit_id` BIGINT UNSIGNED NOT NULL COMMENT '招募标识，关联 recruit.id',
  `user_id` BIGINT UNSIGNED NOT NULL COMMENT '候补用户标识，关联 user.id',
  `application_id` BIGINT UNSIGNED NOT NULL COMMENT '对应申请记录，关联 application.id',
  `queue_no` INT NOT NULL COMMENT '候补顺位，按申请时间升序分配',
  `status` VARCHAR(16) NOT NULL DEFAULT 'waiting' COMMENT '候补状态，5 态',
  `notify_time` DATETIME DEFAULT NULL COMMENT '递补通知发出时刻',
  `expire_time` DATETIME DEFAULT NULL COMMENT '确认截止时刻',
  `confirmed_at` DATETIME DEFAULT NULL COMMENT '确认时刻',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '入队时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  UNIQUE KEY uk_waitlist_recruit_user (recruit_id, user_id),
  KEY idx_waitlist_queue (recruit_id, status, queue_no),
  CONSTRAINT `chk_waitlist_queue` CHECK (`queue_no` >= 1),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
  COMMENT='候补队列表。按申请时间排序产生 queue_no，含递补确认状态机';

-- ---------- trip（行程）----------
DROP TABLE IF EXISTS `trip`;
CREATE TABLE `trip` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `recruit_id` BIGINT UNSIGNED NOT NULL COMMENT '来源招募标识，关联 recruit.id，一团一行',
  `title` VARCHAR(100) NOT NULL COMMENT '行程标题',
  `status` VARCHAR(16) NOT NULL DEFAULT 'not_started' COMMENT '行程状态，5 态',
  `version_seq` INT NOT NULL DEFAULT 0 COMMENT '当前版本号，每次保存递增',
  `current_version_id` BIGINT UNSIGNED DEFAULT NULL COMMENT '当前版本，关联 trip_version.id',
  `locked_at` DATETIME DEFAULT NULL COMMENT '锁定时刻',
  `locked_by` BIGINT UNSIGNED DEFAULT NULL COMMENT '锁定操作人，关联 user.id',
  `started_at` DATETIME DEFAULT NULL COMMENT '开始时刻',
  `ended_at` DATETIME DEFAULT NULL COMMENT '结束时刻',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
  COMMENT='行程表。一团一行，锁定后转只读，解锁仅团主且生成新版本';

-- ---------- trip_day（行程天）----------
DROP TABLE IF EXISTS `trip_day`;
CREATE TABLE `trip_day` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `trip_id` BIGINT UNSIGNED NOT NULL COMMENT '行程标识，关联 trip.id',
  `day_index` INT NOT NULL COMMENT '第几天，从 1 起',
  `title` VARCHAR(64) COMMENT '当天标题，如 Day1 桂林市区',
  `remark` VARCHAR(255) COMMENT '当天备注',
  `sort_order` INT NOT NULL DEFAULT 0 COMMENT '排序',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  UNIQUE KEY uk_day_trip_index (trip_id, day_index),
  CONSTRAINT `chk_day_index` CHECK (`day_index` >= 1),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
  COMMENT='行程天表。按天编排载体，天数可增删但至少保留 1 天';

-- ---------- trip_item（行程地点项）----------
DROP TABLE IF EXISTS `trip_item`;
CREATE TABLE `trip_item` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `trip_id` BIGINT UNSIGNED NOT NULL COMMENT '行程标识，关联 trip.id',
  `day_id` BIGINT UNSIGNED NOT NULL COMMENT '所属天标识，关联 trip_day.id',
  `place_id` BIGINT UNSIGNED DEFAULT NULL COMMENT '关联地点库。为空表示自由输入，无法参与跨度检查',
  `name` VARCHAR(100) NOT NULL COMMENT '地点名称',
  `item_type` VARCHAR(16) NOT NULL DEFAULT 'other' COMMENT '类型：traffic/hotel/meal/spot/other',
  `start_time` TIME DEFAULT NULL COMMENT '开始时间，与 end_time 共同构成编辑锁时段键',
  `end_time` TIME DEFAULT NULL COMMENT '结束时间，不早于 start_time',
  `remark` VARCHAR(255) COMMENT '备注：门票、注意事项',
  `cost` INT DEFAULT NULL COMMENT '预估费用（元）',
  `sort_order` INT NOT NULL DEFAULT 0 COMMENT '当日内排序，由拖拽维护',
  `source` VARCHAR(16) NOT NULL DEFAULT 'custom' COMMENT '来源：library地点库/custom自由输入',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  KEY idx_item_day (day_id, sort_order),
  KEY idx_item_trip (trip_id),
  CONSTRAINT `chk_item_time` CHECK (`end_time` IS NULL OR `start_time` IS NULL OR `end_time` >= `start_time`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
  COMMENT='行程地点项表。item_type 为规则检查输入，start_time/end_time 为编辑锁键来源';

-- ---------- trip_version（行程版本）----------
DROP TABLE IF EXISTS `trip_version`;
CREATE TABLE `trip_version` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `trip_id` BIGINT UNSIGNED NOT NULL COMMENT '行程标识，关联 trip.id',
  `version_no` INT NOT NULL COMMENT '版本号，自 1 起递增',
  `snapshot` JSON NOT NULL COMMENT '整份行程快照：天数与地点项',
  `editor_id` BIGINT UNSIGNED NOT NULL COMMENT '编辑人标识，关联 user.id',
  `editor_name` VARCHAR(32) NOT NULL COMMENT '编辑人昵称，冗余留痕',
  `change_summary` VARCHAR(255) COMMENT '变更摘要，一句话',
  `change_detail` JSON DEFAULT NULL COMMENT '改动条目清单：新增/修改/删除，供并排对比',
  `rollback_from` INT DEFAULT NULL COMMENT '若本版本由回滚生成，指向被回滚的源版本号',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '保存时刻',
  UNIQUE KEY uk_ver_trip_no (trip_id, version_no),
  CONSTRAINT `chk_version_no` CHECK (`version_no` >= 1),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
  COMMENT='行程版本表。只追加，永不 UPDATE、绝不 DELETE';

-- ---------- edit_lock（编辑锁）----------
DROP TABLE IF EXISTS `edit_lock`;
CREATE TABLE `edit_lock` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `trip_id` BIGINT UNSIGNED NOT NULL COMMENT '行程标识，关联 trip.id',
  `day_id` BIGINT UNSIGNED NOT NULL COMMENT '天标识，关联 trip_day.id',
  `time_slot` VARCHAR(16) NOT NULL COMMENT '时段键，如 09:00-11:00',
  `user_id` BIGINT UNSIGNED NOT NULL COMMENT '持锁者标识，关联 user.id',
  `lock_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '加锁时刻',
  `expire_time` DATETIME NOT NULL COMMENT '过期时刻，锁时间加 5 分钟',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  UNIQUE KEY uk_lock_slot (trip_id, day_id, time_slot),
  KEY idx_lock_user (user_id),
  CONSTRAINT `chk_lock_expire` CHECK (`expire_time` > `lock_time`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
  COMMENT='编辑锁表。双键唯一约束，TTL 5 分钟，过期懒清理';

-- ---------- vote（投票）----------
DROP TABLE IF EXISTS `vote`;
CREATE TABLE `vote` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `trip_id` BIGINT UNSIGNED NOT NULL COMMENT '行程标识，关联 trip.id',
  `day_id` BIGINT UNSIGNED NOT NULL COMMENT '冲突时段所属天标识，关联 trip_day.id',
  `initiator_id` BIGINT UNSIGNED NOT NULL COMMENT '投票发起人，关联 user.id',
  `need_approval` TINYINT NOT NULL DEFAULT 0 COMMENT '是否需要团主批准：成员发起为 1',
  `approval_status` VARCHAR(16) NOT NULL DEFAULT 'none' COMMENT '批准状态，4 态',
  `approved_by` BIGINT UNSIGNED DEFAULT NULL COMMENT '批准人，关联 user.id',
  `approved_at` DATETIME DEFAULT NULL COMMENT '批准时刻',
  `status` VARCHAR(16) NOT NULL DEFAULT 'voting' COMMENT '投票状态，5 态',
  `majority_rule` VARCHAR(32) NOT NULL DEFAULT 'relative_plurality' COMMENT '多数规则：相对多数',
  `tie_rule` VARCHAR(16) NOT NULL DEFAULT 'invalid' COMMENT '平票规则：不生效/团主直接决定',
  `result_option_id` BIGINT UNSIGNED DEFAULT NULL COMMENT '胜出的候选地点，关联 vote_option.id',
  `deadline` DATETIME NOT NULL COMMENT '截止时刻，须晚于发起时刻',
  `confirmed_by` BIGINT UNSIGNED DEFAULT NULL COMMENT '确认生效人，关联 user.id',
  `confirmed_at` DATETIME DEFAULT NULL COMMENT '确认生效时刻',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '发起时刻',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  KEY idx_vote_trip (trip_id, status),
  CONSTRAINT `chk_vote_deadline` CHECK (`deadline` > `created_at`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
  COMMENT='投票表。成员发起需团主批准，票数截止前不公示';

-- ---------- vote_option（投票候选地点）----------
DROP TABLE IF EXISTS `vote_option`;
CREATE TABLE `vote_option` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `vote_id` BIGINT UNSIGNED NOT NULL COMMENT '投票标识，关联 vote.id',
  `place_id` BIGINT UNSIGNED DEFAULT NULL COMMENT '关联地点库',
  `name` VARCHAR(100) NOT NULL COMMENT '候选地点名称',
  `remark` VARCHAR(255) COMMENT '候选说明',
  `vote_count` INT NOT NULL DEFAULT 0 COMMENT '得票数，截止前不对外展示',
  `sort_order` INT NOT NULL DEFAULT 0 COMMENT '展示顺序',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  KEY idx_opt_vote (vote_id),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
  COMMENT='投票候选地点表';

-- ---------- vote_ballot（投票记录）----------
DROP TABLE IF EXISTS `vote_ballot`;
CREATE TABLE `vote_ballot` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `vote_id` BIGINT UNSIGNED NOT NULL COMMENT '投票标识，关联 vote.id',
  `option_id` BIGINT UNSIGNED NOT NULL COMMENT '所选候选，关联 vote_option.id',
  `user_id` BIGINT UNSIGNED NOT NULL COMMENT '投票人，关联 user.id',
  `voted_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '投票时刻',
  UNIQUE KEY uk_ballot_vote_user (vote_id, user_id),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
  COMMENT='投票记录表。一人一票，全程留存可审计';

-- ---------- checklist_item（准备清单条目）----------
DROP TABLE IF EXISTS `checklist_item`;
CREATE TABLE `checklist_item` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `trip_id` BIGINT UNSIGNED NOT NULL COMMENT '行程标识，关联 trip.id',
  `name` VARCHAR(100) NOT NULL COMMENT '条目名称，如 租帐篷',
  `category` VARCHAR(32) COMMENT '分类：装备/证件/药品/其他',
  `assign_mode` VARCHAR(16) NOT NULL DEFAULT 'claim' COMMENT '负责人确定方式：claim认领/assign指派',
  `assignee_id` BIGINT UNSIGNED DEFAULT NULL COMMENT '负责人，关联 user.id。指派制下为指定人',
  `status` VARCHAR(16) NOT NULL DEFAULT 'unclaimed' COMMENT '状态，3 态',
  `deadline` DATETIME DEFAULT NULL COMMENT '截止时刻',
  `claimed_at` DATETIME DEFAULT NULL COMMENT '认领时刻',
  `done_at` DATETIME DEFAULT NULL COMMENT '完成时刻',
  `created_by` BIGINT UNSIGNED NOT NULL COMMENT '创建人，关联 user.id',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  KEY idx_check_trip (trip_id, status),
  KEY idx_check_assignee (assignee_id),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
  COMMENT='准备清单条目表。认领制与指派制并存，完成不需团主确认';

-- ---------- rollback_request（回滚申请）----------
DROP TABLE IF EXISTS `rollback_request`;
CREATE TABLE `rollback_request` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `trip_id` BIGINT UNSIGNED NOT NULL COMMENT '行程标识，关联 trip.id',
  `version_id` BIGINT UNSIGNED NOT NULL COMMENT '目标版本，关联 trip_version.id',
  `requester_id` BIGINT UNSIGNED NOT NULL COMMENT '申请人，关联 user.id',
  `reason` VARCHAR(255) NOT NULL COMMENT '申请理由',
  `status` VARCHAR(16) NOT NULL DEFAULT 'pending' COMMENT '状态：pending/approved/rejected',
  `decided_by` BIGINT UNSIGNED DEFAULT NULL COMMENT '处理人，关联 user.id',
  `decided_at` DATETIME DEFAULT NULL COMMENT '处理时刻',
  `reject_reason` VARCHAR(255) COMMENT '驳回理由',
  `expire_at` DATETIME NOT NULL COMMENT '申请过期时刻，发起后 48 小时',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '申请时刻',
  KEY idx_rollback_trip (trip_id, status),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
  COMMENT='回滚申请表。成员申请，团主同意或驳回，48 小时过期';

-- ---------- transfer_request（团主转让申请）----------
DROP TABLE IF EXISTS `transfer_request`;
CREATE TABLE `transfer_request` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `recruit_id` BIGINT UNSIGNED NOT NULL COMMENT '招募标识，关联 recruit.id',
  `from_user_id` BIGINT UNSIGNED NOT NULL COMMENT '转让人，关联 user.id',
  `to_user_id` BIGINT UNSIGNED NOT NULL COMMENT '受让人，关联 user.id',
  `status` VARCHAR(16) NOT NULL DEFAULT 'pending' COMMENT '状态：pending/accepted/rejected',
  `responded_at` DATETIME DEFAULT NULL COMMENT '响应时刻',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '发起时刻',
  KEY idx_transfer_recruit (recruit_id, status),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
  COMMENT='团主转让申请表。须受让人同意，原团主降为普通成员';

-- ---------- notification（通知）----------
DROP TABLE IF EXISTS `notification`;
CREATE TABLE `notification` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` BIGINT UNSIGNED NOT NULL COMMENT '接收人，关联 user.id',
  `notify_type` VARCHAR(32) NOT NULL COMMENT '事件类型，16 态',
  `title` VARCHAR(100) NOT NULL COMMENT '标题',
  `content` VARCHAR(500) COMMENT '正文',
  `related_type` VARCHAR(32) COMMENT '关联对象类型，如 recruit/trip/vote',
  `related_id` BIGINT UNSIGNED DEFAULT NULL COMMENT '关联对象标识',
  `is_read` TINYINT NOT NULL DEFAULT 0 COMMENT '是否已读：0否 1是',
  `read_at` DATETIME DEFAULT NULL COMMENT '已读时刻',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时刻',
  KEY idx_notify_user_read (user_id, is_read, created_at),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
  COMMENT='通知表。站内通知，覆盖 16 类业务事件';

-- ---------- ai_suggestion（AI 建议）----------
DROP TABLE IF EXISTS `ai_suggestion`;
CREATE TABLE `ai_suggestion` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` BIGINT UNSIGNED NOT NULL COMMENT '发起用户，关联 user.id',
  `biz_type` VARCHAR(32) NOT NULL COMMENT '业务类型，3 态',
  `biz_id` BIGINT UNSIGNED DEFAULT NULL COMMENT '关联业务对象标识',
  `content` JSON NOT NULL COMMENT '建议内容，如 3 个风格候选',
  `adopted` TINYINT NOT NULL DEFAULT 0 COMMENT '是否已被用户采用：0否 1是',
  `adopted_at` DATETIME DEFAULT NULL COMMENT '采用时刻',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '生成时刻',
  KEY idx_ai_user_biz (user_id, biz_type),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
  COMMENT='AI 建议表。输出落库，用户确认后才写入业务表';

-- ---------- operation_log（操作日志）----------
DROP TABLE IF EXISTS `operation_log`;
CREATE TABLE `operation_log` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` BIGINT UNSIGNED DEFAULT NULL COMMENT '操作人，关联 user.id',
  `action` VARCHAR(64) NOT NULL COMMENT '操作标识，如 RECRUIT_REVEAL',
  `target_type` VARCHAR(32) COMMENT '对象类型',
  `target_id` BIGINT UNSIGNED DEFAULT NULL COMMENT '对象标识',
  `detail` JSON DEFAULT NULL COMMENT '操作明细',
  `ip` VARCHAR(45) COMMENT '来源 IP',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作时刻',
  KEY idx_log_target (target_type, target_id),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
  COMMENT='操作日志表。关键操作留痕可审计';

-- ---------- fulfillment_record（履约记录）----------
DROP TABLE IF EXISTS `fulfillment_record`;
CREATE TABLE `fulfillment_record` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` BIGINT UNSIGNED NOT NULL COMMENT '当事人，关联 user.id',
  `recruit_id` BIGINT UNSIGNED NOT NULL COMMENT '关联招募，关联 recruit.id',
  `event_type` VARCHAR(16) NOT NULL COMMENT '事件类型，5 态',
  `result_tag` VARCHAR(16) NOT NULL COMMENT '结果标记，3 态',
  `remark` VARCHAR(255) COMMENT '备注，仅团主可见',
  `occurred_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '发生时刻',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  KEY idx_fr_user (user_id, recruit_id),
  KEY idx_fr_recruit (recruit_id),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
  COMMENT='履约记录表。按事件自动生成，作为信用参考';

-- ---------- favorite（收藏）----------
DROP TABLE IF EXISTS `favorite`;
CREATE TABLE `favorite` (
  `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` BIGINT UNSIGNED NOT NULL COMMENT '用户标识，关联 user.id',
  `recruit_id` BIGINT UNSIGNED NOT NULL COMMENT '招募标识，关联 recruit.id',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '收藏时间',
  UNIQUE KEY uk_fav_user_recruit (user_id, recruit_id),
  KEY idx_fav_recruit (recruit_id),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
  COMMENT='收藏表。探索式未揭晓的收藏项仍显示脱敏态';

SET FOREIGN_KEY_CHECKS = 1;
