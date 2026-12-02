package com.travel.platform.dto;

import lombok.Data;

/**
 * 地点搜索查询参数。
 * name / city / placeType 均为可选，不传则不过滤（返回全部，分页）。
 */
@Data
public class PlaceSearchDTO {

    /** 页码，从 1 开始 */
    private Integer pageNum = 1;

    /** 每页条数 */
    private Integer pageSize = 20;

    /** 景点名称（模糊匹配） */
    private String name;

    /** 所属城市（模糊匹配） */
    private String city;

    /** 类型：traffic/hotel/meal/spot/other（等值匹配） */
    private String placeType;
}
