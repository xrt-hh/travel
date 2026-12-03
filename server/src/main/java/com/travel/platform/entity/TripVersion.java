package com.travel.platform.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 行程版本实体。对应表 trip_version。
 * 只追加、永不 UPDATE、绝不 DELETE（无 deleted 列，不加 @TableLogic）。
 * snapshot / change_detail 为 JSON 列，用 String 承接，服务层用 ObjectMapper 序列化/反序列化。
 */
@Data
@TableName("trip_version")
public class TripVersion {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 行程标识，关联 trip.id */
    private Long tripId;

    /** 版本号，自 1 起递增（唯一约束 trip_id + version_no） */
    private Integer versionNo;

    /** 整份行程快照（JSON 字符串）：天与地点项 */
    private String snapshot;

    /** 编辑人标识，关联 user.id */
    private Long editorId;

    /** 编辑人昵称，冗余留痕 */
    private String editorName;

    /** 变更摘要，一句话 */
    private String changeSummary;

    /** 改动条目清单（JSON 字符串），供并排对比 */
    private String changeDetail;

    /** 若本版本由回滚生成，指向被回滚的源版本号 */
    private Integer rollbackFrom;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
