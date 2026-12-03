package com.travel.platform.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 编辑锁实体。对应表 edit_lock。
 * 双键（trip_id + day_id + time_slot）唯一约束，TTL 5 分钟，过期懒清理。
 * 无 deleted 列，不加 @TableLogic。
 */
@Data
@TableName("edit_lock")
public class EditLock {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 行程标识，关联 trip.id */
    private Long tripId;

    /** 天标识，关联 trip_day.id */
    private Long dayId;

    /** 时段键，如 09:00-11:00；整日为 00:00-23:59 */
    private String timeSlot;

    /** 持锁者标识，关联 user.id */
    private Long userId;

    /** 加锁时刻 */
    private LocalDateTime lockTime;

    /** 过期时刻，锁时间加 5 分钟 */
    private LocalDateTime expireTime;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
