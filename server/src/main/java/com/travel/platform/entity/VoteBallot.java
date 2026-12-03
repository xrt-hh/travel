package com.travel.platform.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 投票记录实体。对应表 vote_ballot。
 * 一人一票（唯一约束 vote_id + user_id），全程留存可审计。
 * 无 deleted 列，不加 @TableLogic。
 */
@Data
@TableName("vote_ballot")
public class VoteBallot {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 投票标识，关联 vote.id */
    private Long voteId;

    /** 所选候选，关联 vote_option.id */
    private Long optionId;

    /** 投票人，关联 user.id */
    private Long userId;

    /** 投票时刻 */
    private LocalDateTime votedAt;
}
