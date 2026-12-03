package com.travel.platform.dto;

import lombok.Data;

/**
 * 行程天新增/更新入参。day_index 由后端自动分配（新增时为当前最大 + 1），
 * 前端只需传标题与备注。
 */
@Data
public class TripDayDTO {

    /** 当天标题，如 Day1 桂林市区（可空） */
    private String title;

    /** 当天备注（可空） */
    private String remark;
}
