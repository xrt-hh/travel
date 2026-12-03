package com.travel.platform.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 投票实体。对应表 vote。
 * 成员发起需团主批准（need_approval=1），团主发起直接进入投票。
 * status 5 态：pending_approval 待批准 / voting 进行中 / closed 已截止待确认 / effective 已生效 / invalid 不生效。
 * approval_status 4 态：none 无需批准 / pending 待批 / approved 已批准 / rejected 已驳回。
 * tie_rule：invalid 平票不生效（成员发起）/ owner_decides 平票团主决定（团主发起）。
 * 无 deleted 列，不加 @TableLogic。
 */
@Data
@TableName("vote")
public class Vote {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 行程标识，关联 trip.id */
    private Long tripId;

    /** 冲突时段所属天标识，关联 trip_day.id */
    private Long dayId;

    /** 投票发起人，关联 user.id */
    private Long initiatorId;

    /** 是否需要团主批准：1 是（成员发起）0 否（团主发起） */
    private Integer needApproval;

    /** 批准状态：none/pending/approved/rejected */
    private String approvalStatus;

    /** 批准人，关联 user.id */
    private Long approvedBy;

    /** 批准时刻 */
    private LocalDateTime approvedAt;

    /** 投票状态：pending_approval/voting/closed/effective/invalid */
    private String status;

    /** 多数规则：relative_plurality 相对多数 */
    private String majorityRule;

    /** 平票规则：invalid/owner_decides */
    private String tieRule;

    /** 胜出的候选地点，关联 vote_option.id */
    private Long resultOptionId;

    /** 截止时刻，须晚于发起时刻 */
    private LocalDateTime deadline;

    /** 确认生效人，关联 user.id */
    private Long confirmedBy;

    /** 确认生效时刻 */
    private LocalDateTime confirmedAt;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
