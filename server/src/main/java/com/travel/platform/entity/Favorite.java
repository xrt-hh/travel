package com.travel.platform.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 收藏实体。对应表 favorite。
 * 无 deleted 列 → 物理删除（取消收藏直接删记录）。
 * 唯一约束 (user_id, recruit_id) 防重复收藏。
 */
@Data
@TableName("favorite")
public class Favorite {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 用户标识，关联 user.id */
    private Long userId;

    /** 招募标识，关联 recruit.id */
    private Long recruitId;

    /** 收藏时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
