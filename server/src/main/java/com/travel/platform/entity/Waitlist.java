package com.travel.platform.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 候补队列实体。对应表 waitlist。
 * 按申请时间升序分配 queue_no，含递补确认状态机（waiting/notified/confirmed/expired/cancelled）。
 * 唯一约束 (recruit_id, user_id) 防重复。
 */
@Data
@TableName("waitlist")
public class Waitlist {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 招募标识，关联 recruit.id */
    private Long recruitId;

    /** 候补用户标识，关联 user.id */
    private Long userId;

    /** 对应申请记录，关联 application.id */
    private Long applicationId;

    /** 候补顺位，按申请时间升序分配 */
    private Integer queueNo;

    /** 候补状态 5 态：waiting/notified/confirmed/expired/cancelled */
    private String status;

    /** 递补通知发出时刻 */
    private LocalDateTime notifyTime;

    /** 确认截止时刻 */
    private LocalDateTime expireTime;

    /** 确认时刻 */
    private LocalDateTime confirmedAt;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
