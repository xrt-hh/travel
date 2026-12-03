package com.travel.platform.vo;

import lombok.Data;

import java.util.List;

/**
 * 两版本并排 diff 结果。
 */
@Data
public class TripDiffVO {

    /** 对比基准版本号 */
    private Integer fromVersion;

    /** 对比目标版本号 */
    private Integer toVersion;

    /** 对齐后的天列表 */
    private List<TripDayDiff> days;
}
