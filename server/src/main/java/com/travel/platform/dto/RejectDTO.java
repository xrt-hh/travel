package com.travel.platform.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 审核驳回入参：驳回理由（必填）。
 */
@Data
public class RejectDTO {

    @NotBlank(message = "驳回理由不能为空")
    private String reason;
}
