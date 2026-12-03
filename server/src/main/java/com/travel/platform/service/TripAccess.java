package com.travel.platform.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.travel.platform.common.BusinessException;
import com.travel.platform.common.ResultCode;
import com.travel.platform.entity.Member;
import com.travel.platform.entity.Recruit;
import com.travel.platform.entity.Trip;
import com.travel.platform.mapper.MemberMapper;
import com.travel.platform.mapper.RecruitMapper;
import com.travel.platform.mapper.TripMapper;
import org.springframework.stereotype.Component;

/**
 * 行程访问权限组件（单一来源）。
 * 供 TripService / TripVersionService / EditLockService 复用，避免权限逻辑三处漂移。
 * 读取：团主 / 正式成员 / 候补（未退出）。
 * 编辑：团主 / 正式成员（member_role = owner|member 且未退出）；候补只读。
 */
@Component
public class TripAccess {

    private final TripMapper tripMapper;
    private final RecruitMapper recruitMapper;
    private final MemberMapper memberMapper;

    public TripAccess(TripMapper tripMapper, RecruitMapper recruitMapper, MemberMapper memberMapper) {
        this.tripMapper = tripMapper;
        this.recruitMapper = recruitMapper;
        this.memberMapper = memberMapper;
    }

    /**
     * 校验编辑权限（团主 / 正式成员），返回行程。
     */
    public Trip requireEditor(Long tripId, Long userId) {
        Trip trip = tripMapper.selectById(tripId);
        if (trip == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        Recruit recruit = recruitMapper.selectById(trip.getRecruitId());
        if (recruit == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        if (recruit.getOwnerId().equals(userId)) {
            return trip;
        }
        Long cnt = memberMapper.selectCount(new LambdaQueryWrapper<Member>()
                .eq(Member::getRecruitId, trip.getRecruitId())
                .eq(Member::getUserId, userId)
                .isNull(Member::getLeftAt)
                .in(Member::getMemberRole, "owner", "member"));
        if (cnt == null || cnt == 0) {
            throw new BusinessException(ResultCode.FORBIDDEN);
        }
        return trip;
    }

    /**
     * 校验读取权限（团主 / 成员 / 候补）。
     */
    public void requireReadable(Trip trip, Long userId) {
        Recruit recruit = recruitMapper.selectById(trip.getRecruitId());
        if (recruit == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        if (recruit.getOwnerId().equals(userId)) {
            return;
        }
        Long cnt = memberMapper.selectCount(new LambdaQueryWrapper<Member>()
                .eq(Member::getRecruitId, trip.getRecruitId())
                .eq(Member::getUserId, userId)
                .isNull(Member::getLeftAt));
        if (cnt == null || cnt == 0) {
            throw new BusinessException(ResultCode.FORBIDDEN);
        }
    }
}
