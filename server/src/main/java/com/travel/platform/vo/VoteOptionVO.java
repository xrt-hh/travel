package com.travel.platform.vo;

import lombok.Data;

/**
 * 投票候选地点 VO。
 * voteCount 在投票截止前为 null（脱敏），截止后返回真实票数。
 */
@Data
public class VoteOptionVO {

    private Long id;
    private Long placeId;
    private String name;
    private String remark;
    /** 得票数：截止前 null，截止后真实值 */
    private Integer voteCount;
    private Integer sortOrder;
}
