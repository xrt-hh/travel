package com.travel.platform.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/**
 * 地点项排序入参（当日内拖拽排序持久化）。
 * itemIds 按新顺序排列，须全部属于 dayId。
 */
@Data
public class ReorderDTO {

    /** 目标天，关联 trip_day.id */
    @NotNull(message = "目标天不能为空")
    private Long dayId;

    /** 按新顺序排列的地点项 id 列表 */
    @NotNull(message = "排序列表不能为空")
    private List<Long> itemIds;
}
