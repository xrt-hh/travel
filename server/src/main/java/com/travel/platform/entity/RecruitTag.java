package com.travel.platform.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 招募标签关联实体。对应表 recruit_tag。
 * 招募与标签多对多；无 deleted 字段，不加 @TableLogic。
 */
@Data
@TableName("recruit_tag")
public class RecruitTag {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 招募标识，关联 recruit.id */
    private Long recruitId;

    /** 标签标识，关联 tag.id */
    private Long tagId;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
