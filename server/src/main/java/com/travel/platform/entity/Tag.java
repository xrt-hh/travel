package com.travel.platform.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 标签实体。对应表 tag。
 * 主题标签体系，同时是招募列表页筛选维度来源。
 * 注意：tag 表无 deleted 字段（物理删除），因此不加 @TableLogic。
 */
@Data
@TableName("tag")
public class Tag {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 标签名称 */
    private String name;

    /** 分类：theme 主题 / place 类型 */
    private String tagType;

    /** 展示颜色 */
    private String color;

    /** 排序权重 */
    private Integer sortOrder;

    /** 状态：1 启用 0 停用 */
    private Integer status;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
