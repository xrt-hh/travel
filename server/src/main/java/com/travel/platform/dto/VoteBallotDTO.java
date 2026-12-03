package com.travel.platform.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 投票入参（一人一票）。
 */
@Data
public class VoteBallotDTO {

    /** 所选候选，关联 vote_option.id */
    @NotNull(message = "所选候选不能为空")
    private Long optionId;
}
