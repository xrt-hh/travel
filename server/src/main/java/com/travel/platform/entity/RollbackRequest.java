package com.travel.platform.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 回滚申请实体。对应表 rollback_request。
 * 成员/团主申请，团主同意或驳回，48 小时过期。
 * status：pending 待处理 / approved 已同意（并已执行回滚）/ rejected 已驳回。
 * 无 deleted 列，不加 @TableLogic。
 */
@Data
@TableName("rollback_request")
public class RollbackRequest {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 行程标识，关联 trip.id */
    private Long tripId;

    /** 目标版本，关联 trip_version.id */
    private Long versionId;

    /** 申请人，关联 user.id */
    private Long requesterId;

    /** 申请理由 */
    private String reason;

    /** 状态：pending/approved/rejected */
    private String status;

    /** 处理人，关联 user.id */
    private Long decidedBy;

    /** 处理时刻 */
    private LocalDateTime decidedAt;

    /** 驳回理由 */
    private String rejectReason;

    /** 申请过期时刻，发起后 48 小时 */
    private LocalDateTime expireAt;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
