package com.travel.platform.vo;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 招募列表卡片 VO（F3.1 列表用）。
 * 探索式未揭晓时 destinationId / coverUrl 已脱敏为 null（列表不返回行程草案）。
 */
@Data
public class RecruitListVO {

    private Long id;
    private Long ownerId;
    private String recruitType;
    private String title;
    private String description;
    private String coverUrl;
    private Long destinationId;
    private Integer destinationVisible;
    private Integer budgetMin;
    private Integer budgetMax;
    private String budgetDesc;
    private Integer days;
    private LocalDate startDate;
    private LocalDate endDate;
    private Integer quota;
    private String status;
    private Integer viewCount;
    /** 审核驳回理由（团主「我发布的」视角可见；未驳回为 null） */
    private String rejectReason;
    private LocalDateTime createdAt;

    /** 主题标签名列表（按 sort_order 升序） */
    private List<String> tagNames;

    /** 正式成员数（owner + member，非 backup 且未退出），用于名额状态判定 */
    private Integer memberCount;

    /** 报名人数（正式成员 + 候补，未退出），用于「最热门」排序与展示 */
    private Integer applicantCount;
}
