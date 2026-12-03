package com.travel.platform.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 团主平票直接决定入参（仅团主发起且平票时可用）。
 */
@Data
public class VoteDecideDTO {

    /** 团主选定的候选，关联 vote_option.id */
    @NotNull(message = "选定候选不能为空")
    private Long optionId;
}
