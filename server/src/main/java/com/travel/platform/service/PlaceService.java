package com.travel.platform.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.travel.platform.dto.PlaceSearchDTO;
import com.travel.platform.vo.PlaceVO;

/**
 * 地点服务。
 */
public interface PlaceService {

    /**
     * 地点库搜索（名称/城市/类型 + 分页）。
     */
    Page<PlaceVO> search(PlaceSearchDTO dto);
}
