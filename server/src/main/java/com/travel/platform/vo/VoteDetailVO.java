package com.travel.platform.vo;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/**
 * 投票详情 VO（含候选地点与我的投票）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class VoteDetailVO extends VoteVO {

    /** 候选地点列表 */
    private List<VoteOptionVO> options;

    /** 当前用户已投候选 id，未投为 null */
    private Long myOptionId;
}
