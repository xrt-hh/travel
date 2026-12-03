package com.travel.platform.service;

import com.travel.platform.dto.AcquireLockDTO;
import com.travel.platform.vo.EditLockVO;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 编辑锁服务（P3 模块 C）。
 * 锁粒度 = 天 + 时段，TTL 5 分钟，心跳续期，过期懒清理。
 */
public interface EditLockService {

    /** 时段格式：HH:mm-HH:mm；整日键 */
    String WHOLE_DAY = "00:00-23:59";
    DateTimeFormatter HHMM = DateTimeFormatter.ofPattern("HH:mm");

    /**
     * 由地点项起止时间计算时段键。均空为整日。
     */
    static String slot(LocalTime start, LocalTime end) {
        String s = start == null ? "00:00" : start.format(HHMM);
        String e = end == null ? "23:59" : end.format(HHMM);
        return s + "-" + e;
    }

    /**
     * 获取编辑锁（团主 / 正式成员）。同键被他人占用则抛冲突。
     */
    EditLockVO acquire(Long tripId, Long userId, AcquireLockDTO dto);

    /**
     * 心跳续期（持锁者本人），过期时间 +5 分钟。
     */
    EditLockVO heartbeat(Long tripId, Long userId, Long lockId);

    /**
     * 释放锁（持锁者本人）。
     */
    void release(Long tripId, Long userId, Long lockId);

    /**
     * 查询某天各时段的有效占用（团主 / 成员 / 候补可读），供前端时段只读展示。
     */
    List<EditLockVO> listLocks(Long tripId, Long userId, Long dayId);
}
