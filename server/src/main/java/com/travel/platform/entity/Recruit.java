package com.travel.platform.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 招募实体。对应表 recruit。
 * 本表含 deleted 逻辑删除字段，故打 @TableLogic（与 user 表一致）。
 * draft_itinerary / reveal_log 为 JSON 列，用 Object + JacksonTypeHandler 承接，
 * 行程草案具体结构在 F6 行程共建 / T1.10 前端编辑器阶段细化。
 */
@Data
@TableName(value = "recruit", autoResultMap = true)
public class Recruit {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 团主标识，关联 user.id，可转让 */
    private Long ownerId;

    /** 类型：normal 普通 / explore 探索式 */
    private String recruitType;

    /** 标题。探索式不得含地名 */
    private String title;

    /** 描述文案 */
    private String description;

    /** 封面图。探索式揭晓前不公开 */
    private String coverUrl;

    /** 目的地，关联 place.id。探索式存于私密区（destination_visible=0） */
    private Long destinationId;

    /** 目的地是否对外可见：1 是 0 否。探索式未揭晓为 0 */
    private Integer destinationVisible;

    /** 行程草案快照（JSON）。探索式未揭晓整体不可见 */
    @TableField(typeHandler = JacksonTypeHandler.class)
    private Object draftItinerary;

    /** 行程草案是否对外可见：1 是 0 否 */
    private Integer draftVisible;

    /** 预算下限（元/人） */
    private Integer budgetMin;

    /** 预算上限（元/人） */
    private Integer budgetMax;

    /** 费用说明：是否含交通住宿、如何分摊 */
    private String budgetDesc;

    /** 天数，与起止日期一致 */
    private Integer days;

    /** 出发日期 */
    private LocalDate startDate;

    /** 结束日期，不早于出发日期 */
    private LocalDate endDate;

    /** 招募截止时间，早于出发日期 */
    private LocalDateTime recruitDeadline;

    /** 名额，正式成员数不得超过此值 */
    private Integer quota;

    /** 递补确认时限（小时），6–72 */
    private Integer backupConfirmHours;

    /** 招募状态 8 态：draft/pending/recruiting/waiting/formed/finished/failed/cancelled */
    private String status;

    /** 审核驳回理由（管理员驳回时写入，团主修改重提时清空） */
    private String rejectReason;

    /** 同行要求：性别偏好，可空为不限制 */
    private String genderReq;

    /** 同行要求：年龄段，可空为不限制 */
    private String ageReq;

    /** 同行要求：体力要求，可空为不限制 */
    private String fitnessReq;

    /** 探索式是否已揭晓：0 否 1 是 */
    private Integer revealed;

    /** 揭晓时刻 */
    private LocalDateTime revealTime;

    /** 揭晓日志（JSON）：操作人与时刻 */
    @TableField(typeHandler = JacksonTypeHandler.class)
    private Object revealLog;

    /** 浏览次数 */
    private Integer viewCount;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;

    /** 逻辑删除：0 正常 1 已删。仅本表与 user 表启用软删。 */
    @TableLogic(value = "0", delval = "1")
    private Integer deleted;
}
