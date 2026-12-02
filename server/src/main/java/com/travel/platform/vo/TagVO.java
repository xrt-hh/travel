package com.travel.platform.vo;

import lombok.Data;

/**
 * 标签返回 VO（标签云用）。
 */
@Data
public class TagVO {

    private Long id;

    private String name;

    /** 分类：theme 主题 / place 类型 */
    private String tagType;

    /** 展示颜色 */
    private String color;
}
