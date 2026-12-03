package com.travel.platform.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 投票列表项 VO（不含各选项票数明细）。
 */
@Data
public class VoteVO {

    private Long id;
    private Long tripId;
    private Long dayId;
    private Integer dayIndex;
    private Long initiatorId;
    private String initiatorName;
    /** 投票状态：pending_approval/voting/closed/effective/invalid */
    private String status;
    /** 批准状态：none/pending/approved/rejected */
    private String approvalStatus;
    private Integer needApproval;
    /** 平票规则：invalid/owner_decides */
    private String tieRule;
    private LocalDateTime deadline;
    private Long resultOptionId;
    private String resultName;
    /** 已投人数（截止前也可见） */
    private Integer votedCount;
    private LocalDateTime createdAt;
}
