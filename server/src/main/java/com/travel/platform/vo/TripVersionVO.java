package com.travel.platform.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 行程版本列表项 VO（不含全量快照，避免列表接口过重）。
 */
@Data
public class TripVersionVO {

    private Long id;
    private Integer versionNo;
    private Long editorId;
    private String editorName;
    private String changeSummary;
    /** 若由回滚生成，指向源版本号 */
    private Integer rollbackFrom;
    private LocalDateTime createdAt;
}
