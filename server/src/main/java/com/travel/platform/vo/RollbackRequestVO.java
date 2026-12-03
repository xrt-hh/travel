package com.travel.platform.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 回滚申请 VO。
 */
@Data
public class RollbackRequestVO {

    private Long id;
    private Long tripId;
    /** 目标版本 trip_version.id */
    private Long versionId;
    /** 目标版本号（回显用） */
    private Integer versionNo;
    private Long requesterId;
    private String requesterName;
    private String reason;
    private String status;
    private Long decidedBy;
    private LocalDateTime decidedAt;
    private String rejectReason;
    private LocalDateTime expireAt;
    private LocalDateTime createdAt;
}
