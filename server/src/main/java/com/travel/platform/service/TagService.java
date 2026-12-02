package com.travel.platform.service;

import com.travel.platform.vo.TagVO;

import java.util.List;

/**
 * 标签服务。
 */
public interface TagService {

    /**
     * 主题标签列表（标签云 + 列表筛选维度来源）。
     * 仅返回启用的主题标签，按 sort_order 升序。
     */
    List<TagVO> listThemes();
}
