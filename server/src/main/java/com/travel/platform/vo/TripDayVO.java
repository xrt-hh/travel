package com.travel.platform.vo;

import lombok.Data;

import java.util.List;

/**
 * 行程天 VO，含当日地点项列表。
 */
@Data
public class TripDayVO {

    private Long id;
    private Integer dayIndex;
    private String title;
    private String remark;
    private Integer sortOrder;
    private List<TripItemVO> items;
}
