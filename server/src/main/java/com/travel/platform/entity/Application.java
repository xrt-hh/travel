package com.travel.platform.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 报名申请实体。对应表 application。
 * 无 deleted 列，申请记录不物理删除（取消招募时保留为 cancelled）。
 * 唯一约束 (recruit_id, user_id) 防重复报名。
 */
@Data
@TableName("application")
public class Application {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 招募标识，关联 recruit.id */
    private Long recruitId;

    /** 申请人标识，关联 user.id */
    private Long userId;

    /** 申请理由（必填，50 字内） */
    private String reason;

    /** 同行偏好补充（选填） */
    private String extraPref;

    /** 申请状态 6 态：pending/approved/rejected/backup/withdrawn/cancelled */
    private String status;

    /** 审批时刻 */
    private LocalDateTime decidedAt;

    /** 审批人，关联 user.id */
    private Long decidedBy;

    /** 拒绝理由，随通知发给申请人 */
    private String rejectReason;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
