package com.travel.platform.vo;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 行程版本详情 VO（含整份快照与改动清单）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class TripVersionDetailVO extends TripVersionVO {

    /** 整份行程快照（JSON 字符串） */
    private String snapshot;

    /** 改动条目清单（JSON 字符串） */
    private String changeDetail;
}
