package com.travel.platform.vo;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 招募返回 VO。
 */
@Data
public class RecruitVO {

    private Long id;
    private Long ownerId;
    private String recruitType;
    private String title;
    private String description;
    private String coverUrl;
    private Long destinationId;
    private Integer destinationVisible;
    private Object draftItinerary;
    private Integer draftVisible;
    private Integer budgetMin;
    private Integer budgetMax;
    private String budgetDesc;
    private Integer days;
    private LocalDate startDate;
    private LocalDate endDate;
    private LocalDateTime recruitDeadline;
    private Integer quota;
    private Integer backupConfirmHours;
    private String status;
    /** 审核驳回理由（团主视角可见；未驳回为 null） */
    private String rejectReason;
    private String genderReq;
    private String ageReq;
    private String fitnessReq;
    private Integer revealed;
    private Integer viewCount;

    /** 主题标签名列表（详情概览段展示） */
    private List<String> tagNames;

    /** 目的地名称（普通招募公开可见；探索式未揭晓为 null） */
    private String destinationName;

    /** 当前登录用户是否已收藏（游客 / 未登录为 null） */
    private Boolean favorited;

    /** 正式成员数（owner + member，非 backup 且未退出），详情页名额状态展示用 */
    private Integer memberCount;

    /** 报名人数（正式成员 + 候补，未退出） */
    private Integer applicantCount;
}
