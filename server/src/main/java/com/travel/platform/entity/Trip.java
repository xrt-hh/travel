package com.travel.platform.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 行程实体。对应表 trip。
 * 一团一行（recruit_id 唯一关联），成团后由定时任务生成。
 * 注意：trip 表无 deleted 字段（物理删除），因此不加 @TableLogic。
 * status 5 态，初始化默认为 not_started；版本/锁字段本轮（模块 A）先建好但不启用。
 */
@Data
@TableName("trip")
public class Trip {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 来源招募标识，关联 recruit.id，一团一行 */
    private Long recruitId;

    /** 行程标题（成团时取招募标题） */
    private String title;

    /** 行程状态 5 态：not_started 等（默认 not_started） */
    private String status;

    /** 当前版本号，每次保存递增 */
    private Integer versionSeq;

    /** 当前版本，关联 trip_version.id（模块 B 启用） */
    private Long currentVersionId;

    /** 锁定时刻（模块 C 启用） */
    private LocalDateTime lockedAt;

    /** 锁定操作人，关联 user.id（模块 C 启用） */
    private Long lockedBy;

    /** 开始时刻 */
    private LocalDateTime startedAt;

    /** 结束时刻 */
    private LocalDateTime endedAt;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
