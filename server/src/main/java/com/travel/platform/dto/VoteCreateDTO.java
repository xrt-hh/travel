package com.travel.platform.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 发起投票入参。团主发起直接进入投票，成员发起进入待批准。
 */
@Data
public class VoteCreateDTO {

    /** 冲突时段所属天，关联 trip_day.id */
    @NotNull(message = "所属天不能为空")
    private Long dayId;

    /** 截止时刻，须晚于发起时刻 */
    @NotNull(message = "截止时间不能为空")
    private LocalDateTime deadline;

    /** 候选地点列表，至少 2 个 */
    @NotEmpty(message = "候选地点不能为空")
    @Valid
    private List<VoteOptionDTO> options;
}
