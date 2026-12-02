package com.travel.platform.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.travel.platform.common.Result;
import com.travel.platform.dto.PlaceSearchDTO;
import com.travel.platform.service.PlaceService;
import com.travel.platform.vo.PlaceVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 地点库接口。
 */
@RestController
@RequestMapping("/api/place")
public class PlaceController {

    private final PlaceService placeService;

    public PlaceController(PlaceService placeService) {
        this.placeService = placeService;
    }

    /**
     * 地点库搜索（名称/城市/类型 + 分页）。登录态。
     */
    @GetMapping("/search")
    public Result<Page<PlaceVO>> search(PlaceSearchDTO dto) {
        return Result.success(placeService.search(dto));
    }
}
