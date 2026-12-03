package com.travel.platform.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 驳回回滚申请入参。
 */
@Data
public class RollbackRejectDTO {

    /** 驳回理由 */
    @NotBlank(message = "驳回理由不能为空")
    @Size(max = 255, message = "驳回理由不能超过 255 字")
    private String rejectReason;
}
