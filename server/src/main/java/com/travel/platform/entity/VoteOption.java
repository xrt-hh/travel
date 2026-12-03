package com.travel.platform.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 投票候选地点实体。对应表 vote_option。
 * vote_count 截止前不对外展示。
 * 无 deleted 列，不加 @TableLogic。
 */
@Data
@TableName("vote_option")
public class VoteOption {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 投票标识，关联 vote.id */
    private Long voteId;

    /** 关联地点库，可空表示自由输入 */
    private Long placeId;

    /** 候选地点名称 */
    private String name;

    /** 候选说明 */
    private String remark;

    /** 得票数，截止前不对外展示 */
    private Integer voteCount;

    /** 展示顺序 */
    private Integer sortOrder;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
