package com.travel.platform.vo;

import lombok.Data;

import java.time.LocalTime;

/**
 * 行程地点项 VO。
 */
@Data
public class TripItemVO {

    private Long id;
    private Long dayId;
    private Long placeId;
    /** 地点库名称（placeId 非空时回填） */
    private String placeName;
    private String name;
    private String itemType;
    private LocalTime startTime;
    private LocalTime endTime;
    private String remark;
    private Integer cost;
    private Integer sortOrder;
    /** 来源：library / custom */
    private String source;
}
