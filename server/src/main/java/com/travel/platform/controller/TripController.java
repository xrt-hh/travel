package com.travel.platform.controller;

import com.travel.platform.common.Result;
import com.travel.platform.common.UserContext;
import com.travel.platform.dto.ReorderDTO;
import com.travel.platform.dto.TripDayDTO;
import com.travel.platform.dto.TripItemDTO;
import com.travel.platform.service.TripService;
import com.travel.platform.vo.TripDayVO;
import com.travel.platform.vo.TripItemVO;
import com.travel.platform.vo.TripVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 行程接口（P3 行程共建 · 模块 A）。均需登录。
 * 详情：团主 / 成员 / 候补可读；编辑（天/地点项 CRUD + 排序）：仅团主。
 */
@RestController
@RequestMapping("/api/trip")
public class TripController {

    private final TripService tripService;

    public TripController(TripService tripService) {
        this.tripService = tripService;
    }

    /**
     * 行程详情。
     */
    @GetMapping("/{tripId}")
    public Result<TripVO> detail(@PathVariable Long tripId) {
        return Result.success(tripService.detail(tripId, UserContext.getUserId()));
    }

    /**
     * 按招募查行程（供招募详情页跳转到行程编辑页）。
     */
    @GetMapping("/by-recruit/{recruitId}")
    public Result<TripVO> detailByRecruit(@PathVariable Long recruitId) {
        return Result.success(tripService.detailByRecruit(recruitId, UserContext.getUserId()));
    }

    /**
     * 新增一天（团主）。
     */
    @PostMapping("/{tripId}/day")
    public Result<TripDayVO> addDay(@PathVariable Long tripId, @Valid @RequestBody TripDayDTO dto) {
        return Result.success(tripService.addDay(tripId, UserContext.getUserId(), dto));
    }

    /**
     * 修改某天（团主）。
     */
    @PutMapping("/{tripId}/day/{dayId}")
    public Result<TripDayVO> updateDay(@PathVariable Long tripId, @PathVariable Long dayId,
                                       @Valid @RequestBody TripDayDTO dto) {
        return Result.success(tripService.updateDay(tripId, UserContext.getUserId(), dayId, dto));
    }

    /**
     * 删除某天（团主，至少保留 1 天）。
     */
    @DeleteMapping("/{tripId}/day/{dayId}")
    public Result<Void> deleteDay(@PathVariable Long tripId, @PathVariable Long dayId) {
        tripService.deleteDay(tripId, UserContext.getUserId(), dayId);
        return Result.success();
    }

    /**
     * 新增地点项（团主）。
     */
    @PostMapping("/{tripId}/item")
    public Result<TripItemVO> addItem(@PathVariable Long tripId, @Valid @RequestBody TripItemDTO dto) {
        return Result.success(tripService.addItem(tripId, UserContext.getUserId(), dto));
    }

    /**
     * 修改地点项（团主）。
     */
    @PutMapping("/{tripId}/item/{itemId}")
    public Result<TripItemVO> updateItem(@PathVariable Long tripId, @PathVariable Long itemId,
                                         @Valid @RequestBody TripItemDTO dto) {
        return Result.success(tripService.updateItem(tripId, UserContext.getUserId(), itemId, dto));
    }

    /**
     * 删除地点项（团主）。
     */
    @DeleteMapping("/{tripId}/item/{itemId}")
    public Result<Void> deleteItem(@PathVariable Long tripId, @PathVariable Long itemId) {
        tripService.deleteItem(tripId, UserContext.getUserId(), itemId);
        return Result.success();
    }

    /**
     * 地点项排序（团主，当日内拖拽排序持久化）。
     */
    @PostMapping("/{tripId}/items/reorder")
    public Result<Void> reorder(@PathVariable Long tripId, @Valid @RequestBody ReorderDTO dto) {
        tripService.reorderItems(tripId, UserContext.getUserId(), dto);
        return Result.success();
    }
}
