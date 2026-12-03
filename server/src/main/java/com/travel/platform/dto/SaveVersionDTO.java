package com.travel.platform.dto;

import lombok.Data;

/**
 * 保存行程版本入参。变更摘要可空，为空时后端生成默认摘要。
 */
@Data
public class SaveVersionDTO {

    /** 变更摘要，一句话（可空） */
    private String changeSummary;
}
