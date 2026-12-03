package com.travel.platform.vo;

import lombok.Data;

import java.util.List;

/**
 * 天并排 diff 结果。按 dayIndex 对齐，含天内地点项 diff。
 */
@Data
public class TripDayDiff {

    /** 第几天（对齐键） */
    private Integer dayIndex;

    /** 状态：unchanged / added / removed / modified */
    private String status;

    /** 变更前标题 */
    private String titleFrom;

    /** 变更后标题 */
    private String titleTo;

    /** 变更前备注 */
    private String remarkFrom;

    /** 变更后备注 */
    private String remarkTo;

    /** 天级字段变化（title / remark） */
    private List<FieldChange> fieldChanges;

    /** 天内地点项 diff */
    private List<TripItemDiff> items;
}
