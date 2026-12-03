package com.travel.platform.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 投票候选地点入参（嵌套于 VoteCreateDTO）。
 */
@Data
public class VoteOptionDTO {

    /** 关联地点库 place.id，可空表示自由输入 */
    private Long placeId;

    /** 候选地点名称 */
    @NotBlank(message = "候选地点名称不能为空")
    @Size(max = 100, message = "候选地点名称不能超过 100 字")
    private String name;

    /** 候选说明（可空） */
    private String remark;
}
