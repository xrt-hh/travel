package com.travel.platform.vo;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 招募审核列表项 VO。附带「自动体检」问题清单，供管理员肉眼判断。
 */
@Data
public class RecruitAuditVO {

    private Long id;
    private Long ownerId;
    private String recruitType;
    private String title;
    private String description;
    private String coverUrl;
    private String status;
    private LocalDate startDate;
    private LocalDate endDate;
    private LocalDateTime createdAt;

    /** 自动体检发现的问题（空 = 形式项基本合规） */
    private List<String> issues;
}
