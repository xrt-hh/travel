package com.travel.platform.controller;

import com.travel.platform.common.Result;
import com.travel.platform.common.UserContext;
import com.travel.platform.dto.VoteBallotDTO;
import com.travel.platform.dto.VoteCreateDTO;
import com.travel.platform.dto.VoteDecideDTO;
import com.travel.platform.service.VoteService;
import com.travel.platform.vo.VoteDetailVO;
import com.travel.platform.vo.VoteVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 投票接口（P3 模块 D · T3.9~T3.11）。均需登录。
 * 发起/投票 = 团主/正式成员；批准/驳回/决定 = 团主；确认生效 = 发起人；列表/详情成员可读。
 */
@RestController
@RequestMapping("/api")
public class VoteController {

    private final VoteService voteService;

    public VoteController(VoteService voteService) {
        this.voteService = voteService;
    }

    /**
     * 发起投票（团主直接进入投票，成员进入待批准）。
     */
    @PostMapping("/trip/{tripId}/vote")
    public Result<VoteVO> create(@PathVariable Long tripId, @Valid @RequestBody VoteCreateDTO dto) {
        return Result.success(voteService.create(tripId, UserContext.getUserId(), dto));
    }

    /**
     * 该行程投票列表（成员可读）。
     */
    @GetMapping("/trip/{tripId}/votes")
    public Result<List<VoteVO>> list(@PathVariable Long tripId) {
        return Result.success(voteService.list(tripId, UserContext.getUserId()));
    }

    /**
     * 投票详情（截止前票数脱敏，截止后揭晓）。
     */
    @GetMapping("/vote/{voteId}")
    public Result<VoteDetailVO> detail(@PathVariable Long voteId) {
        return Result.success(voteService.detail(voteId, UserContext.getUserId()));
    }

    /**
     * 团主批准成员发起的投票。
     */
    @PostMapping("/vote/{voteId}/approve")
    public Result<VoteVO> approve(@PathVariable Long voteId) {
        return Result.success(voteService.approve(voteId, UserContext.getUserId()));
    }

    /**
     * 团主驳回成员发起的投票。
     */
    @PostMapping("/vote/{voteId}/reject")
    public Result<VoteVO> reject(@PathVariable Long voteId) {
        return Result.success(voteService.reject(voteId, UserContext.getUserId()));
    }

    /**
     * 投票（一人一票，截止前，不可改票）。
     */
    @PostMapping("/vote/{voteId}/ballot")
    public Result<VoteVO> ballot(@PathVariable Long voteId, @Valid @RequestBody VoteBallotDTO dto) {
        return Result.success(voteService.ballot(voteId, UserContext.getUserId(), dto));
    }

    /**
     * 团主平票直接决定（仅团主发起且平票未决）。
     */
    @PostMapping("/vote/{voteId}/decide")
    public Result<VoteVO> decide(@PathVariable Long voteId, @Valid @RequestBody VoteDecideDTO dto) {
        return Result.success(voteService.decide(voteId, UserContext.getUserId(), dto));
    }

    /**
     * 发起人确认结果写入行程并生成新版本。
     */
    @PostMapping("/vote/{voteId}/confirm")
    public Result<VoteVO> confirm(@PathVariable Long voteId) {
        return Result.success(voteService.confirm(voteId, UserContext.getUserId()));
    }
}
