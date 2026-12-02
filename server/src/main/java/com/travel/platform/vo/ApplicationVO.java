package com.travel.platform.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 报名申请 VO（团主审批列表用）。含申请留言 + 申请人资料卡 + 候补名次。
 */
@Data
public class ApplicationVO {

    private Long id;
    private Long recruitId;
    private Long userId;
    private String reason;
    private String extraPref;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime decidedAt;
    private String rejectReason;

    /** 招募标题（我的申请列表展示用） */
    private String recruitTitle;

    /** 申请人资料卡 */
    private String nickname;
    private String avatar;
    private Integer gender;
    private String ageRange;
    private String city;

    /** 候补名次（进入候补时才有） */
    private Integer queueNo;
}
