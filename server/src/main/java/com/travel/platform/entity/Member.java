package com.travel.platform.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 成员实体。对应表 member。
 * member_role：owner 团主 / member 正式成员 / backup 候补。
 * 正式成员 = member_role != backup 且未退出（left_at 为 null），是名额判定唯一依据。
 * 唯一约束 (recruit_id, user_id) 防重复。
 */
@Data
@TableName("member")
public class Member {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 招募标识，关联 recruit.id */
    private Long recruitId;

    /** 成员标识，关联 user.id */
    private Long userId;

    /** 成员角色：owner/member/backup */
    private String memberRole;

    /** 加入时间 */
    private LocalDateTime joinedAt;

    /** 退出时间 */
    private LocalDateTime leftAt;

    /** 退出类型：none/volunteer/approved/special */
    private String exitType;

    /** 退出原因（按 exit_type 决定公开范围） */
    private String leftReason;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
