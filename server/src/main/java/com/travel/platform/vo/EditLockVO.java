package com.travel.platform.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 编辑锁 VO。含持锁者昵称与剩余秒数（前端展示倒计时）。
 */
@Data
public class EditLockVO {

    private Long id;
    private Long tripId;
    private Long dayId;
    private String timeSlot;
    private Long userId;
    private String holderName;
    private LocalDateTime lockTime;
    private LocalDateTime expireTime;
    /** 剩余有效秒数，过期返回 0 或负数 */
    private Long remainingSeconds;
}
