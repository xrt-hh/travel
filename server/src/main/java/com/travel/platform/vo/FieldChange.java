package com.travel.platform.vo;

import lombok.Data;

/**
 * 字段级变更项。from/to 为变更前/后的值（可为 null）。
 */
@Data
public class FieldChange {

    /** 字段名，如 title / remark / name / itemType / startTime / endTime / cost / placeId */
    private String field;

    /** 变更前值 */
    private Object from;

    /** 变更后值 */
    private Object to;
}
