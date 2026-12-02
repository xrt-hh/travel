package com.travel.platform.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 地点卡片返回 VO（搜索/列表用）。
 */
@Data
public class PlaceVO {

    private Long id;

    private String name;

    private String city;

    private String province;

    private String placeType;

    /** 标签，逗号分隔字符串拆分为数组 */
    private List<String> tags;

    /** 人均参考费用（元） */
    private Integer avgCost;

    /** 建议游玩时长（分钟） */
    private Integer durationMin;

    private String description;

    private BigDecimal lng;

    private BigDecimal lat;
}
