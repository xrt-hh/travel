package com.travel.platform.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalTime;

/**
 * 行程地点项新增/更新入参。
 * 6 字段：名称/类型/开始/结束/备注/费用 + 关联地点库 place_id。
 */
@Data
public class TripItemDTO {

    /** 所属天（新增时必填；更新时以路径 itemId 为准，可忽略） */
    private Long dayId;

    /** 关联地点库 place.id，为空表示自由输入 */
    private Long placeId;

    @NotBlank(message = "地点名称不能为空")
    @Size(max = 100, message = "地点名称不能超过 100 字")
    private String name;

    /** 类型：traffic/hotel/meal/spot/other，默认 other */
    private String itemType;

    /** 开始时间（可空） */
    private LocalTime startTime;

    /** 结束时间，不早于 startTime（可空） */
    private LocalTime endTime;

    /** 备注：门票、注意事项（可空） */
    private String remark;

    /** 预估费用（元，可空） */
    private Integer cost;
}
