package com.travel.platform.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 获取编辑锁入参。锁粒度 = 某天 + 时段。
 */
@Data
public class AcquireLockDTO {

    /** 目标天，关联 trip_day.id */
    @NotNull(message = "目标天不能为空")
    private Long dayId;

    /** 时段键，如 09:00-11:00；缺省为整日 00:00-23:59 */
    private String timeSlot;
}
