package com.travel.platform.vo;

import lombok.Data;

import java.util.List;

/**
 * 地点项并排 diff 结果。按 name 对齐，逐项标记状态。
 */
@Data
public class TripItemDiff {

    /** 地点名称（对齐键） */
    private String name;

    /** 状态：unchanged / added / removed / modified */
    private String status;

    /** 字段级变化（added/removed 时为全部字段，modified 时仅变化字段） */
    private List<FieldChange> fieldChanges;
}
