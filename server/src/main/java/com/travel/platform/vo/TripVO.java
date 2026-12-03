package com.travel.platform.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 行程详情 VO（含天数与地点项嵌套结构）。
 */
@Data
public class TripVO {

    private Long id;
    private Long recruitId;
    private String title;
    private String status;
    private Integer versionSeq;
    private LocalDateTime createdAt;
    /** 天列表，按 day_index 升序 */
    private List<TripDayVO> days;
}
