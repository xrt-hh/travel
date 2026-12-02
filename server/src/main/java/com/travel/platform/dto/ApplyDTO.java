package com.travel.platform.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 报名申请入参：必填申请理由（50 字内）+ 选填同行偏好补充。
 */
@Data
public class ApplyDTO {

    @NotBlank(message = "申请理由不能为空")
    @Size(max = 50, message = "申请理由需在 50 字内")
    private String reason;

    /** 同行偏好补充（选填） */
    private String extraPref;
}
