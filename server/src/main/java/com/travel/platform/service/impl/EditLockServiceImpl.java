package com.travel.platform.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.travel.platform.common.BusinessException;
import com.travel.platform.common.ResultCode;
import com.travel.platform.dto.AcquireLockDTO;
import com.travel.platform.entity.EditLock;
import com.travel.platform.entity.Trip;
import com.travel.platform.entity.TripDay;
import com.travel.platform.entity.User;
import com.travel.platform.mapper.EditLockMapper;
import com.travel.platform.mapper.TripDayMapper;
import com.travel.platform.mapper.TripMapper;
import com.travel.platform.mapper.UserMapper;
import com.travel.platform.service.EditLockService;
import com.travel.platform.service.TripAccess;
import com.travel.platform.vo.EditLockVO;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 编辑锁服务实现（P3 模块 C）。
 * 双键（trip_id + day_id + time_slot）唯一约束兜底，TTL 5 分钟，
 * 心跳续期 +5 分钟，查询/加锁时懒清理过期锁。
 */
@Service
public class EditLockServiceImpl implements EditLockService {

    private final EditLockMapper editLockMapper;
    private final TripMapper tripMapper;
    private final TripDayMapper tripDayMapper;
    private final UserMapper userMapper;
    private final TripAccess tripAccess;

    public EditLockServiceImpl(EditLockMapper editLockMapper, TripMapper tripMapper,
                               TripDayMapper tripDayMapper, UserMapper userMapper,
                               TripAccess tripAccess) {
        this.editLockMapper = editLockMapper;
        this.tripMapper = tripMapper;
        this.tripDayMapper = tripDayMapper;
        this.userMapper = userMapper;
        this.tripAccess = tripAccess;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public EditLockVO acquire(Long tripId, Long userId, AcquireLockDTO dto) {
        tripAccess.requireEditor(tripId, userId);
        TripDay day = tripDayMapper.selectById(dto.getDayId());
        if (day == null || !day.getTripId().equals(tripId)) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        String slot = normalizeSlot(dto.getTimeSlot());
        LocalDateTime now = LocalDateTime.now();
        cleanExpired(tripId, now);

        EditLock existing = findValid(tripId, dto.getDayId(), slot);
        if (existing != null) {
            if (existing.getUserId().equals(userId)) {
                // 本人已持锁 → 续期
                existing.setExpireTime(now.plusMinutes(5));
                editLockMapper.updateById(existing);
                return toVO(existing);
            }
            throw new BusinessException(409, "该时段正被 " + nickname(existing.getUserId()) + " 编辑");
        }

        EditLock lock = new EditLock();
        lock.setTripId(tripId);
        lock.setDayId(dto.getDayId());
        lock.setTimeSlot(slot);
        lock.setUserId(userId);
        lock.setLockTime(now);
        lock.setExpireTime(now.plusMinutes(5));
        try {
            editLockMapper.insert(lock);
        } catch (DuplicateKeyException e) {
            // 并发抢锁，唯一约束兜底：重查实际持有者
            EditLock winner = findValid(tripId, dto.getDayId(), slot);
            if (winner != null && !winner.getUserId().equals(userId)) {
                throw new BusinessException(409, "该时段正被 " + nickname(winner.getUserId()) + " 编辑");
            }
            throw new BusinessException(409, "该时段已被占用");
        }
        return toVO(lock);
    }

    @Override
    public EditLockVO heartbeat(Long tripId, Long userId, Long lockId) {
        EditLock lock = editLockMapper.selectById(lockId);
        if (lock == null || !lock.getTripId().equals(tripId)) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        if (!lock.getUserId().equals(userId)) {
            throw new BusinessException(ResultCode.FORBIDDEN);
        }
        LocalDateTime now = LocalDateTime.now();
        if (lock.getExpireTime().isBefore(now)) {
            throw new BusinessException("锁已过期，请重新获取");
        }
        lock.setExpireTime(now.plusMinutes(5));
        editLockMapper.updateById(lock);
        return toVO(lock);
    }

    @Override
    public void release(Long tripId, Long userId, Long lockId) {
        EditLock lock = editLockMapper.selectById(lockId);
        if (lock == null || !lock.getTripId().equals(tripId)) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        if (!lock.getUserId().equals(userId)) {
            throw new BusinessException(ResultCode.FORBIDDEN);
        }
        editLockMapper.deleteById(lockId);
    }

    @Override
    public List<EditLockVO> listLocks(Long tripId, Long userId, Long dayId) {
        Trip trip = tripMapper.selectById(tripId);
        if (trip == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        tripAccess.requireReadable(trip, userId);
        LocalDateTime now = LocalDateTime.now();
        cleanExpired(tripId, now);
        List<EditLock> locks = editLockMapper.selectList(new LambdaQueryWrapper<EditLock>()
                .eq(EditLock::getTripId, tripId)
                .eq(dayId != null, EditLock::getDayId, dayId)
                .gt(EditLock::getExpireTime, now)
                .orderByAsc(EditLock::getTimeSlot));
        return locks.stream().map(this::toVO).collect(Collectors.toList());
    }

    // ==================== 私有辅助 ====================

    private void cleanExpired(Long tripId, LocalDateTime now) {
        editLockMapper.delete(new LambdaQueryWrapper<EditLock>()
                .eq(EditLock::getTripId, tripId)
                .le(EditLock::getExpireTime, now));
    }

    private EditLock findValid(Long tripId, Long dayId, String slot) {
        return editLockMapper.selectOne(new LambdaQueryWrapper<EditLock>()
                .eq(EditLock::getTripId, tripId)
                .eq(EditLock::getDayId, dayId)
                .eq(EditLock::getTimeSlot, slot));
    }

    private String normalizeSlot(String slot) {
        if (slot == null || slot.isBlank()) {
            return WHOLE_DAY;
        }
        return slot.trim();
    }

    private EditLockVO toVO(EditLock lock) {
        EditLockVO vo = new EditLockVO();
        vo.setId(lock.getId());
        vo.setTripId(lock.getTripId());
        vo.setDayId(lock.getDayId());
        vo.setTimeSlot(lock.getTimeSlot());
        vo.setUserId(lock.getUserId());
        vo.setHolderName(nickname(lock.getUserId()));
        vo.setLockTime(lock.getLockTime());
        vo.setExpireTime(lock.getExpireTime());
        vo.setRemainingSeconds(Duration.between(LocalDateTime.now(), lock.getExpireTime()).getSeconds());
        return vo;
    }

    private String nickname(Long userId) {
        User u = userMapper.selectById(userId);
        return u == null ? "用户" + userId : (u.getNickname() == null ? "用户" + userId : u.getNickname());
    }
}
