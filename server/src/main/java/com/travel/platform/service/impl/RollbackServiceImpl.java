package com.travel.platform.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.travel.platform.common.BusinessException;
import com.travel.platform.common.ResultCode;
import com.travel.platform.dto.RollbackRejectDTO;
import com.travel.platform.dto.RollbackRequestDTO;
import com.travel.platform.entity.Recruit;
import com.travel.platform.entity.RollbackRequest;
import com.travel.platform.entity.Trip;
import com.travel.platform.entity.TripVersion;
import com.travel.platform.entity.User;
import com.travel.platform.mapper.RecruitMapper;
import com.travel.platform.mapper.RollbackRequestMapper;
import com.travel.platform.mapper.TripMapper;
import com.travel.platform.mapper.TripVersionMapper;
import com.travel.platform.mapper.UserMapper;
import com.travel.platform.service.RollbackService;
import com.travel.platform.service.TripAccess;
import com.travel.platform.service.TripVersionService;
import com.travel.platform.vo.RollbackRequestVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 回滚申请服务实现（P3 模块 D · T3.8）。
 * 同意回滚时：取目标版本快照 → 重建行程 → 生成新版本（rollback_from 指向源版本号）。
 */
@Service
public class RollbackServiceImpl implements RollbackService {

    private final RollbackRequestMapper rollbackRequestMapper;
    private final TripMapper tripMapper;
    private final TripVersionMapper tripVersionMapper;
    private final RecruitMapper recruitMapper;
    private final UserMapper userMapper;
    private final TripAccess tripAccess;
    private final TripVersionService tripVersionService;

    public RollbackServiceImpl(RollbackRequestMapper rollbackRequestMapper, TripMapper tripMapper,
                               TripVersionMapper tripVersionMapper, RecruitMapper recruitMapper,
                               UserMapper userMapper, TripAccess tripAccess,
                               TripVersionService tripVersionService) {
        this.rollbackRequestMapper = rollbackRequestMapper;
        this.tripMapper = tripMapper;
        this.tripVersionMapper = tripVersionMapper;
        this.recruitMapper = recruitMapper;
        this.userMapper = userMapper;
        this.tripAccess = tripAccess;
        this.tripVersionService = tripVersionService;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RollbackRequestVO submit(Long tripId, Long userId, Long versionId, RollbackRequestDTO dto) {
        tripAccess.requireEditor(tripId, userId);
        // 目标版本必须属于该行程
        TripVersion tv = tripVersionMapper.selectById(versionId);
        if (tv == null || !tv.getTripId().equals(tripId)) {
            throw new BusinessException("目标版本不存在或不属于该行程");
        }
        RollbackRequest req = new RollbackRequest();
        req.setTripId(tripId);
        req.setVersionId(versionId);
        req.setRequesterId(userId);
        req.setReason(dto.getReason().trim());
        req.setStatus("pending");
        req.setExpireAt(LocalDateTime.now().plusHours(48));
        rollbackRequestMapper.insert(req);
        return toVO(req);
    }

    @Override
    public List<RollbackRequestVO> listRequests(Long tripId, Long userId) {
        Trip trip = tripMapper.selectById(tripId);
        if (trip == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        tripAccess.requireReadable(trip, userId);
        List<RollbackRequest> list = rollbackRequestMapper.selectList(new LambdaQueryWrapper<RollbackRequest>()
                .eq(RollbackRequest::getTripId, tripId)
                .orderByDesc(RollbackRequest::getCreatedAt));
        List<RollbackRequestVO> result = new ArrayList<>();
        for (RollbackRequest req : list) {
            result.add(toVO(req));
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RollbackRequestVO approve(Long requestId, Long ownerId) {
        RollbackRequest req = requirePending(requestId, ownerId);
        Trip trip = tripMapper.selectById(req.getTripId());
        if (trip == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        TripVersion target = tripVersionMapper.selectById(req.getVersionId());
        if (target == null) {
            throw new BusinessException("目标版本不存在");
        }
        // 重建行程 + 生成回滚新版本
        tripVersionService.restoreFromSnapshot(trip.getId(), target.getSnapshot());
        tripVersionService.saveRollbackVersion(trip.getId(), ownerId, target.getVersionNo());

        req.setStatus("approved");
        req.setDecidedBy(ownerId);
        req.setDecidedAt(LocalDateTime.now());
        rollbackRequestMapper.updateById(req);
        return toVO(req);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void reject(Long requestId, Long ownerId, RollbackRejectDTO dto) {
        RollbackRequest req = requirePending(requestId, ownerId);
        req.setStatus("rejected");
        req.setDecidedBy(ownerId);
        req.setDecidedAt(LocalDateTime.now());
        req.setRejectReason(dto.getRejectReason().trim());
        rollbackRequestMapper.updateById(req);
    }

    // ==================== 私有辅助 ====================

    /** 校验申请存在、待处理、未过期，且操作人为团主。 */
    private RollbackRequest requirePending(Long requestId, Long ownerId) {
        RollbackRequest req = rollbackRequestMapper.selectById(requestId);
        if (req == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        if (!"pending".equals(req.getStatus())) {
            throw new BusinessException("该申请已处理，无法重复操作");
        }
        if (req.getExpireAt() != null && req.getExpireAt().isBefore(LocalDateTime.now())) {
            throw new BusinessException("该申请已过期");
        }
        requireOwner(req.getTripId(), ownerId);
        return req;
    }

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

    private RollbackRequestVO toVO(RollbackRequest req) {
        RollbackRequestVO vo = new RollbackRequestVO();
        vo.setId(req.getId());
        vo.setTripId(req.getTripId());
        vo.setVersionId(req.getVersionId());
        vo.setRequesterId(req.getRequesterId());
        vo.setRequesterName(nickname(req.getRequesterId()));
        vo.setReason(req.getReason());
        vo.setStatus(req.getStatus());
        vo.setDecidedBy(req.getDecidedBy());
        vo.setDecidedAt(req.getDecidedAt());
        vo.setRejectReason(req.getRejectReason());
        vo.setExpireAt(req.getExpireAt());
        vo.setCreatedAt(req.getCreatedAt());
        TripVersion tv = tripVersionMapper.selectById(req.getVersionId());
        if (tv != null) {
            vo.setVersionNo(tv.getVersionNo());
        }
        return vo;
    }

    private String nickname(Long userId) {
        User u = userMapper.selectById(userId);
        return u == null ? "用户" + userId : (u.getNickname() == null ? "用户" + userId : u.getNickname());
    }
}
