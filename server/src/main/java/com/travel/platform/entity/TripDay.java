package com.travel.platform.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 行程天实体。对应表 trip_day。
 * 按天编排载体，天数可增删但至少保留 1 天。
 * day_index 从 1 起，唯一约束 (trip_id, day_index)；无 deleted 列，不加 @TableLogic。
 */
@Data
@TableName("trip_day")
public class TripDay {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 行程标识，关联 trip.id */
    private Long tripId;

    /** 第几天，从 1 起 */
    private Integer dayIndex;

    /** 当天标题，如 Day1 桂林市区 */
    private String title;

    /** 当天备注 */
    private String remark;

    /** 排序（与 day_index 一致，保留字段） */
    private Integer sortOrder;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
