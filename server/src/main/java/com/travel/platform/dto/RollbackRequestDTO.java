package com.travel.platform.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 提交回滚申请入参。
 */
@Data
public class RollbackRequestDTO {

    /** 申请理由 */
    @NotBlank(message = "申请理由不能为空")
    @Size(max = 255, message = "申请理由不能超过 255 字")
    private String reason;
}
