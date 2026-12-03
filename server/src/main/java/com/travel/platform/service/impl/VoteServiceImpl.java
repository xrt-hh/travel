package com.travel.platform.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.travel.platform.common.BusinessException;
import com.travel.platform.common.ResultCode;
import com.travel.platform.dto.SaveVersionDTO;
import com.travel.platform.dto.VoteBallotDTO;
import com.travel.platform.dto.VoteCreateDTO;
import com.travel.platform.dto.VoteDecideDTO;
import com.travel.platform.dto.VoteOptionDTO;
import com.travel.platform.entity.Recruit;
import com.travel.platform.entity.Trip;
import com.travel.platform.entity.TripDay;
import com.travel.platform.entity.TripItem;
import com.travel.platform.entity.User;
import com.travel.platform.entity.Vote;
import com.travel.platform.entity.VoteBallot;
import com.travel.platform.entity.VoteOption;
import com.travel.platform.mapper.RecruitMapper;
import com.travel.platform.mapper.TripDayMapper;
import com.travel.platform.mapper.TripItemMapper;
import com.travel.platform.mapper.TripMapper;
import com.travel.platform.mapper.UserMapper;
import com.travel.platform.mapper.VoteBallotMapper;
import com.travel.platform.mapper.VoteMapper;
import com.travel.platform.mapper.VoteOptionMapper;
import com.travel.platform.service.TripAccess;
import com.travel.platform.service.TripVersionService;
import com.travel.platform.service.VoteService;
import com.travel.platform.vo.VoteDetailVO;
import com.travel.platform.vo.VoteOptionVO;
import com.travel.platform.vo.VoteVO;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 投票服务实现（P3 模块 D · T3.9~T3.11）。
 * 结算采用「懒触发 + 定时任务兜底」：detail/confirm 触发即时结算，settleExpired 由定时任务批量兜底。
 */
@Service
public class VoteServiceImpl implements VoteService {

    private final VoteMapper voteMapper;
    private final VoteOptionMapper voteOptionMapper;
    private final VoteBallotMapper voteBallotMapper;
    private final TripMapper tripMapper;
    private final TripDayMapper tripDayMapper;
    private final TripItemMapper tripItemMapper;
    private final RecruitMapper recruitMapper;
    private final UserMapper userMapper;
    private final TripAccess tripAccess;
    private final TripVersionService tripVersionService;
    private final JdbcTemplate jdbcTemplate;

    public VoteServiceImpl(VoteMapper voteMapper, VoteOptionMapper voteOptionMapper,
                           VoteBallotMapper voteBallotMapper, TripMapper tripMapper,
                           TripDayMapper tripDayMapper, TripItemMapper tripItemMapper,
                           RecruitMapper recruitMapper, UserMapper userMapper,
                           TripAccess tripAccess, TripVersionService tripVersionService,
                           JdbcTemplate jdbcTemplate) {
        this.voteMapper = voteMapper;
        this.voteOptionMapper = voteOptionMapper;
        this.voteBallotMapper = voteBallotMapper;
        this.tripMapper = tripMapper;
        this.tripDayMapper = tripDayMapper;
        this.tripItemMapper = tripItemMapper;
        this.recruitMapper = recruitMapper;
        this.userMapper = userMapper;
        this.tripAccess = tripAccess;
        this.tripVersionService = tripVersionService;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public VoteVO create(Long tripId, Long userId, VoteCreateDTO dto) {
        Trip trip = tripAccess.requireEditor(tripId, userId);
        TripDay day = tripDayMapper.selectById(dto.getDayId());
        if (day == null || !day.getTripId().equals(tripId)) {
            throw new BusinessException("所属天不存在");
        }
        if (dto.getDeadline() == null || !dto.getDeadline().isAfter(LocalDateTime.now())) {
            throw new BusinessException("截止时间须晚于当前时间");
        }
        if (dto.getOptions() == null || dto.getOptions().size() < 2) {
            throw new BusinessException("候选地点至少 2 个");
        }
        // 同一天已有进行中的投票则拒绝
        Long active = voteMapper.selectCount(new LambdaQueryWrapper<Vote>()
                .eq(Vote::getTripId, tripId)
                .eq(Vote::getDayId, dto.getDayId())
                .in(Vote::getStatus, "pending_approval", "voting"));
        if (active != null && active > 0) {
            throw new BusinessException("该天已有进行中的投票");
        }

        Recruit recruit = recruitMapper.selectById(trip.getRecruitId());
        boolean owner = recruit != null && recruit.getOwnerId().equals(userId);

        Vote vote = new Vote();
        vote.setTripId(tripId);
        vote.setDayId(dto.getDayId());
        vote.setInitiatorId(userId);
        vote.setNeedApproval(owner ? 0 : 1);
        vote.setApprovalStatus(owner ? "none" : "pending");
        vote.setStatus(owner ? "voting" : "pending_approval");
        vote.setMajorityRule("relative_plurality");
        vote.setTieRule(owner ? "owner_decides" : "invalid");
        vote.setDeadline(dto.getDeadline());
        voteMapper.insert(vote);

        int sort = 0;
        for (VoteOptionDTO od : dto.getOptions()) {
            VoteOption o = new VoteOption();
            o.setVoteId(vote.getId());
            o.setPlaceId(od.getPlaceId());
            o.setName(od.getName().trim());
            o.setRemark(od.getRemark());
            o.setVoteCount(0);
            o.setSortOrder(sort++);
            voteOptionMapper.insert(o);
        }
        return buildVoteVO(vote);
    }

    @Override
    public List<VoteVO> list(Long tripId, Long userId) {
        Trip trip = tripMapper.selectById(tripId);
        if (trip == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        tripAccess.requireReadable(trip, userId);
        List<Vote> votes = voteMapper.selectList(new LambdaQueryWrapper<Vote>()
                .eq(Vote::getTripId, tripId)
                .orderByDesc(Vote::getCreatedAt));
        List<VoteVO> result = new ArrayList<>();
        for (Vote v : votes) {
            result.add(buildVoteVO(v));
        }
        return result;
    }

    @Override
    public VoteDetailVO detail(Long voteId, Long userId) {
        Vote vote = voteMapper.selectById(voteId);
        if (vote == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        Trip trip = tripMapper.selectById(vote.getTripId());
        if (trip == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        tripAccess.requireReadable(trip, userId);
        settleIfDue(vote);

        VoteDetailVO vo = new VoteDetailVO();
        fillVoteBase(vo, vote);

        boolean revealed = isRevealed(vote.getStatus());
        List<VoteOption> options = voteOptionMapper.selectList(new LambdaQueryWrapper<VoteOption>()
                .eq(VoteOption::getVoteId, voteId)
                .orderByAsc(VoteOption::getSortOrder));
        List<VoteOptionVO> optionVOs = new ArrayList<>();
        for (VoteOption o : options) {
            VoteOptionVO ov = new VoteOptionVO();
            ov.setId(o.getId());
            ov.setPlaceId(o.getPlaceId());
            ov.setName(o.getName());
            ov.setRemark(o.getRemark());
            ov.setSortOrder(o.getSortOrder());
            ov.setVoteCount(revealed ? o.getVoteCount() : null);
            optionVOs.add(ov);
        }
        vo.setOptions(optionVOs);

        VoteBallot mine = voteBallotMapper.selectOne(new LambdaQueryWrapper<VoteBallot>()
                .eq(VoteBallot::getVoteId, voteId)
                .eq(VoteBallot::getUserId, userId));
        vo.setMyOptionId(mine == null ? null : mine.getOptionId());
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public VoteVO approve(Long voteId, Long ownerId) {
        Vote vote = voteMapper.selectById(voteId);
        if (vote == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        if (!"pending_approval".equals(vote.getStatus())) {
            throw new BusinessException("该投票不处于待批准状态");
        }
        requireOwner(vote.getTripId(), ownerId);
        if (vote.getDeadline() != null && !vote.getDeadline().isAfter(LocalDateTime.now())) {
            throw new BusinessException("已过截止时间，无法批准");
        }
        vote.setStatus("voting");
        vote.setApprovalStatus("approved");
        vote.setApprovedBy(ownerId);
        vote.setApprovedAt(LocalDateTime.now());
        voteMapper.updateById(vote);
        return buildVoteVO(vote);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public VoteVO reject(Long voteId, Long ownerId) {
        Vote vote = voteMapper.selectById(voteId);
        if (vote == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        if (!"pending_approval".equals(vote.getStatus())) {
            throw new BusinessException("该投票不处于待批准状态");
        }
        requireOwner(vote.getTripId(), ownerId);
        vote.setStatus("invalid");
        vote.setApprovalStatus("rejected");
        vote.setApprovedBy(ownerId);
        vote.setApprovedAt(LocalDateTime.now());
        voteMapper.updateById(vote);
        return buildVoteVO(vote);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public VoteVO ballot(Long voteId, Long userId, VoteBallotDTO dto) {
        Vote vote = voteMapper.selectById(voteId);
        if (vote == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        if (!"voting".equals(vote.getStatus())) {
            throw new BusinessException("投票未开放或已截止");
        }
        if (vote.getDeadline() != null && !vote.getDeadline().isAfter(LocalDateTime.now())) {
            throw new BusinessException("已过截止时间，无法投票");
        }
        tripAccess.requireEditor(vote.getTripId(), userId);
        VoteOption option = voteOptionMapper.selectById(dto.getOptionId());
        if (option == null || !option.getVoteId().equals(voteId)) {
            throw new BusinessException("候选地点不存在");
        }
        Long cnt = voteBallotMapper.selectCount(new LambdaQueryWrapper<VoteBallot>()
                .eq(VoteBallot::getVoteId, voteId)
                .eq(VoteBallot::getUserId, userId));
        if (cnt != null && cnt > 0) {
            throw new BusinessException("已投过票，不可重复投票");
        }
        VoteBallot ballot = new VoteBallot();
        ballot.setVoteId(voteId);
        ballot.setOptionId(dto.getOptionId());
        ballot.setUserId(userId);
        ballot.setVotedAt(LocalDateTime.now());
        try {
            voteBallotMapper.insert(ballot);
        } catch (DataIntegrityViolationException e) {
            throw new BusinessException("已投过票，不可重复投票");
        }
        return buildVoteVO(vote);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public VoteVO decide(Long voteId, Long ownerId, VoteDecideDTO dto) {
        Vote vote = voteMapper.selectById(voteId);
        if (vote == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        settleIfDue(vote);
        if (!"closed".equals(vote.getStatus())) {
            throw new BusinessException("当前不可直接决定");
        }
        if (!"owner_decides".equals(vote.getTieRule())) {
            throw new BusinessException("非团主发起，平票不生效");
        }
        requireOwner(vote.getTripId(), ownerId);
        VoteOption option = voteOptionMapper.selectById(dto.getOptionId());
        if (option == null || !option.getVoteId().equals(voteId)) {
            throw new BusinessException("候选地点不存在");
        }
        vote.setResultOptionId(option.getId());
        voteMapper.updateById(vote);
        return buildVoteVO(vote);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public VoteVO confirm(Long voteId, Long userId) {
        Vote vote = voteMapper.selectById(voteId);
        if (vote == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        settleIfDue(vote);
        if (!"closed".equals(vote.getStatus())) {
            throw new BusinessException("投票未出结果，无法确认生效");
        }
        if (vote.getResultOptionId() == null) {
            throw new BusinessException("投票结果未确定");
        }
        if (!vote.getInitiatorId().equals(userId)) {
            throw new BusinessException("仅投票发起人可确认生效");
        }
        VoteOption option = voteOptionMapper.selectById(vote.getResultOptionId());
        if (option == null) {
            throw new BusinessException("胜出候选不存在");
        }
        TripDay day = tripDayMapper.selectById(vote.getDayId());
        if (day == null || !day.getTripId().equals(vote.getTripId())) {
            throw new BusinessException("所属天已不存在，无法写入");
        }
        // 胜出地点写入行程
        TripItem item = new TripItem();
        item.setTripId(vote.getTripId());
        item.setDayId(vote.getDayId());
        item.setPlaceId(option.getPlaceId());
        item.setName(option.getName());
        item.setItemType("spot");
        item.setRemark(option.getRemark());
        item.setSource(option.getPlaceId() != null ? "library" : "custom");
        item.setSortOrder(nextItemSort(vote.getDayId()));
        tripItemMapper.insert(item);

        // 生成新版本
        SaveVersionDTO sv = new SaveVersionDTO();
        sv.setChangeSummary("投票结果：胜出「" + option.getName() + "」");
        tripVersionService.saveVersion(vote.getTripId(), userId, sv);

        vote.setStatus("effective");
        vote.setConfirmedBy(userId);
        vote.setConfirmedAt(LocalDateTime.now());
        voteMapper.updateById(vote);
        return buildVoteVO(vote);
    }

    @Override
    public int settleExpired() {
        List<Vote> votes = voteMapper.selectList(new LambdaQueryWrapper<Vote>()
                .eq(Vote::getStatus, "voting")
                .le(Vote::getDeadline, LocalDateTime.now()));
        int n = 0;
        for (Vote v : votes) {
            settleOne(v);
            n++;
        }
        return n;
    }

    // ==================== 结算 ====================

    private void settleIfDue(Vote vote) {
        if ("voting".equals(vote.getStatus()) && vote.getDeadline() != null
                && !vote.getDeadline().isAfter(LocalDateTime.now())) {
            settleOne(vote);
        }
    }

    private void settleOne(Vote vote) {
        List<VoteOption> options = voteOptionMapper.selectList(new LambdaQueryWrapper<VoteOption>()
                .eq(VoteOption::getVoteId, vote.getId())
                .orderByAsc(VoteOption::getSortOrder));
        List<VoteBallot> ballots = voteBallotMapper.selectList(new LambdaQueryWrapper<VoteBallot>()
                .eq(VoteBallot::getVoteId, vote.getId()));

        // 无人投票 → 不生效
        if (ballots.isEmpty()) {
            vote.setStatus("invalid");
            voteMapper.updateById(vote);
            return;
        }
        // 统计票数并回写
        Map<Long, Integer> counts = new HashMap<>();
        for (VoteBallot b : ballots) {
            counts.merge(b.getOptionId(), 1, Integer::sum);
        }
        for (VoteOption o : options) {
            o.setVoteCount(counts.getOrDefault(o.getId(), 0));
            voteOptionMapper.updateById(o);
        }
        int max = options.stream()
                .mapToInt(o -> o.getVoteCount() == null ? 0 : o.getVoteCount())
                .max().orElse(0);
        List<VoteOption> winners = options.stream()
                .filter(o -> (o.getVoteCount() == null ? 0 : o.getVoteCount()) == max)
                .toList();
        if (winners.size() == 1) {
            vote.setResultOptionId(winners.get(0).getId());
            vote.setStatus("closed");
        } else {
            // 平票：团主发起由团主决定，成员发起不生效
            if ("owner_decides".equals(vote.getTieRule())) {
                vote.setStatus("closed");
            } else {
                vote.setStatus("invalid");
            }
        }
        voteMapper.updateById(vote);
    }

    private boolean isRevealed(String status) {
        return "closed".equals(status) || "effective".equals(status) || "invalid".equals(status);
    }

    // ==================== VO 组装 ====================

    private VoteVO buildVoteVO(Vote vote) {
        VoteVO vo = new VoteVO();
        fillVoteBase(vo, vote);
        return vo;
    }

    private void fillVoteBase(VoteVO vo, Vote vote) {
        vo.setId(vote.getId());
        vo.setTripId(vote.getTripId());
        vo.setDayId(vote.getDayId());
        vo.setInitiatorId(vote.getInitiatorId());
        vo.setInitiatorName(nickname(vote.getInitiatorId()));
        vo.setStatus(vote.getStatus());
        vo.setApprovalStatus(vote.getApprovalStatus());
        vo.setNeedApproval(vote.getNeedApproval());
        vo.setTieRule(vote.getTieRule());
        vo.setDeadline(vote.getDeadline());
        vo.setResultOptionId(vote.getResultOptionId());
        vo.setCreatedAt(vote.getCreatedAt());
        Long c = voteBallotMapper.selectCount(new LambdaQueryWrapper<VoteBallot>()
                .eq(VoteBallot::getVoteId, vote.getId()));
        vo.setVotedCount(c == null ? 0 : c.intValue());
        TripDay day = tripDayMapper.selectById(vote.getDayId());
        vo.setDayIndex(day == null ? null : day.getDayIndex());
        if (vote.getResultOptionId() != null) {
            VoteOption o = voteOptionMapper.selectById(vote.getResultOptionId());
            vo.setResultName(o == null ? null : o.getName());
        }
    }

    // ==================== 私有辅助 ====================

    private void requireOwner(Long tripId, Long ownerId) {
        Trip trip = tripMapper.selectById(tripId);
        if (trip == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        Recruit recruit = recruitMapper.selectById(trip.getRecruitId());
        if (recruit == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        if (!recruit.getOwnerId().equals(ownerId)) {
            throw new BusinessException(ResultCode.FORBIDDEN);
        }
    }

    private int nextItemSort(Long dayId) {
        Integer max = jdbcTemplate.queryForObject(
                "SELECT COALESCE(MAX(sort_order), -1) FROM trip_item WHERE day_id = ?",
                Integer.class, dayId);
        return (max == null ? -1 : max) + 1;
    }

    private String nickname(Long userId) {
        User u = userMapper.selectById(userId);
        return u == null ? "用户" + userId : (u.getNickname() == null ? "用户" + userId : u.getNickname());
    }
}
