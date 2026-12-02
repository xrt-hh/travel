package com.travel.platform.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 地点实体。对应表 place。
 * 注意：place 表无 deleted 字段（物理删除），因此不加 @TableLogic。
 */
@Data
@TableName("place")
public class Place {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 景点名称 */
    private String name;

    /** 所属城市 */
    private String city;

    /** 所属省份 */
    private String province;

    /** 经度，用于大圆距离计算 */
    private BigDecimal lng;

    /** 纬度，用于大圆距离计算 */
    private BigDecimal lat;

    /** 类型：traffic/hotel/meal/spot/other */
    private String placeType;

    /** 建议游玩时长（分钟） */
    private Integer durationMin;

    /** 人均参考费用（元） */
    private Integer avgCost;

    /** 简介 */
    private String description;

    /** 标签，逗号分隔 */
    private String tags;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
