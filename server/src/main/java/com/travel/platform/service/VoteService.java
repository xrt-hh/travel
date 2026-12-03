package com.travel.platform.service;

import com.travel.platform.dto.VoteBallotDTO;
import com.travel.platform.dto.VoteCreateDTO;
import com.travel.platform.dto.VoteDecideDTO;
import com.travel.platform.vo.VoteDetailVO;
import com.travel.platform.vo.VoteVO;

import java.util.List;

/**
 * 投票服务（P3 模块 D · T3.9~T3.11）。
 * 团主发起直接投票；成员发起需团主批准；截止前票数脱敏，截止后揭晓；
 * 相对多数，平票按 tie_rule 裁决；发起人确认后写入行程并生成新版本。
 */
public interface VoteService {

    /**
     * 发起投票（团主直接 voting，成员进入 pending_approval）+ 候选地点录入。
     */
    VoteVO create(Long tripId, Long userId, VoteCreateDTO dto);

    /**
     * 该行程投票列表（团主 / 成员 / 候补可读），时间倒序。
     */
    List<VoteVO> list(Long tripId, Long userId);

    /**
     * 投票详情：截止前各选项票数脱敏（只回已投人数与我的选择），截止后揭晓。
     */
    VoteDetailVO detail(Long voteId, Long userId);

    /**
     * 团主批准成员发起的投票 → 进入 voting。
     */
    VoteVO approve(Long voteId, Long ownerId);

    /**
     * 团主驳回成员发起的投票 → invalid。
     */
    VoteVO reject(Long voteId, Long ownerId);

    /**
     * 投票（团主 / 正式成员，一人一票，截止前，不可改票）。
     */
    VoteVO ballot(Long voteId, Long userId, VoteBallotDTO dto);

    /**
     * 团主平票直接决定（仅团主发起且平票未决时可用）。
     */
    VoteVO decide(Long voteId, Long ownerId, VoteDecideDTO dto);

    /**
     * 发起人确认结果写入行程并生成新版本 → effective。
     */
    VoteVO confirm(Long voteId, Long userId);

    /**
     * 批量结算已截止投票（供定时任务兜底）。返回结算条数。
     */
    int settleExpired();
}
