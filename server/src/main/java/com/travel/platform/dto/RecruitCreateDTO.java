package com.travel.platform.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 招募发布入参。一个 DTO 覆盖普通 / 探索式两套表单，
 * 服务层按 recruitType 分支处理可见性标记与地名校验。
 */
@Data
public class RecruitCreateDTO {

    @NotBlank(message = "招募类型不能为空")
    @Pattern(regexp = "^(normal|explore)$", message = "招募类型只能是 normal 或 explore")
    private String recruitType;

    @NotBlank(message = "标题不能为空")
    @Size(max = 100, message = "标题不能超过 100 字")
    private String title;

    /** 描述文案 */
    private String description;

    /** 封面图 URL */
    private String coverUrl;

    /** 目的地，关联 place.id；探索式也填，但存于私密区 */
    private Long destinationId;

    /** 行程草案快照（JSON，可选） */
    private Object draftItinerary;

    /** 预算下限（元/人） */
    private Integer budgetMin;

    /** 预算上限（元/人） */
    private Integer budgetMax;

    /** 费用说明 */
    private String budgetDesc;

    /** 天数，与起止日期一致，可空 */
    private Integer days;

    @NotNull(message = "出发日期不能为空")
    private LocalDate startDate;

    @NotNull(message = "结束日期不能为空")
    private LocalDate endDate;

    @NotNull(message = "招募截止时间不能为空")
    private LocalDateTime recruitDeadline;

    @NotNull(message = "名额不能为空")
    @Min(value = 1, message = "名额至少为 1")
    private Integer quota;

    /** 递补确认时限（小时），6–72，缺省 24 */
    private Integer backupConfirmHours;

    /** 同行要求：性别偏好 */
    private String genderReq;

    /** 同行要求：年龄段 */
    private String ageReq;

    /** 同行要求：体力要求 */
    private String fitnessReq;

    /** 主题标签 ID 列表（可选），发布时写入 recruit_tag 关联表 */
    private List<Long> tagIds;

    /** 是否直接提交审核：true=pending，false/空=draft */
    private Boolean submitNow;
}
