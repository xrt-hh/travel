package com.travel.platform.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * 行程地点项实体。对应表 trip_item。
 * item_type 为规则检查输入，start_time/end_time 为编辑锁键来源（模块 C 启用）。
 * 无 deleted 列，不加 @TableLogic。
 */
@Data
@TableName("trip_item")
public class TripItem {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 行程标识，关联 trip.id */
    private Long tripId;

    /** 所属天标识，关联 trip_day.id */
    private Long dayId;

    /** 关联地点库。为空表示自由输入 */
    private Long placeId;

    /** 地点名称 */
    private String name;

    /** 类型：traffic/hotel/meal/spot/other */
    private String itemType;

    /** 开始时间 */
    private LocalTime startTime;

    /** 结束时间，不早于 start_time */
    private LocalTime endTime;

    /** 备注：门票、注意事项 */
    private String remark;

    /** 预估费用（元） */
    private Integer cost;

    /** 当日内排序，由拖拽维护 */
    private Integer sortOrder;

    /** 来源：library 地点库 / custom 自由输入 */
    private String source;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
