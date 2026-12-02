package com.travel.platform.dto;

import lombok.Data;

import java.time.LocalDate;
import java.util.List;

/**
 * 招募列表查询参数（6 维度筛选 + 3 排序 + 搜索 + 分页）。
 * 全部可选，不传则不过滤（默认最新发布、只展示招募中）。
 */
@Data
public class RecruitListDTO {

    /** 页码，从 1 开始 */
    private Integer pageNum = 1;

    /** 每页条数 */
    private Integer pageSize = 20;

    // ---- 6 维度筛选 ----

    /** 维度1：主题标签 id 列表（多选 OR，任一命中即返回） */
    private List<Long> tagIds;

    /** 维度2：招募类型 normal/explore */
    private String recruitType;

    /** 维度3：出发日期区间 */
    private LocalDate startDateFrom;
    private LocalDate startDateTo;

    /** 维度4：天数区间 */
    private Integer daysMin;
    private Integer daysMax;

    /** 维度5：预算区间（交集语义，与招募预算区间有重叠即命中） */
    private Integer budgetMin;
    private Integer budgetMax;

    /** 维度6：名额状态 available（仍有名额）/ full（已满） */
    private String quotaStatus;

    // ---- 排序 ----

    /** 排序：latest 最新发布（默认）/ soonest 即将出发 / hottest 最热门 */
    private String sort = "latest";

    // ---- 搜索 ----

    /** 关键字：模糊匹配标题 + 描述 + 标签名（不搜目的地） */
    private String keyword;
}
