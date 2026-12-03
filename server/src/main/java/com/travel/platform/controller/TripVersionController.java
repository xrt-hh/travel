package com.travel.platform.controller;

import com.travel.platform.common.Result;
import com.travel.platform.common.UserContext;
import com.travel.platform.dto.SaveVersionDTO;
import com.travel.platform.service.TripVersionService;
import com.travel.platform.vo.TripDiffVO;
import com.travel.platform.vo.TripVersionDetailVO;
import com.travel.platform.vo.TripVersionVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 行程版本接口（P3 模块 B）。均需登录。
 * 列表/详情/diff 成员可读；保存版本 = 编辑权限（团主/正式成员）。
 */
@RestController
@RequestMapping("/api/trip")
public class TripVersionController {

    private final TripVersionService tripVersionService;

    public TripVersionController(TripVersionService tripVersionService) {
        this.tripVersionService = tripVersionService;
    }

    /**
     * 保存当前行程为新版本（团主/正式成员）。
     */
    @PostMapping("/{tripId}/version")
    public Result<TripVersionVO> saveVersion(@PathVariable Long tripId,
                                             @Valid @RequestBody SaveVersionDTO dto) {
        return Result.success(tripVersionService.saveVersion(tripId, UserContext.getUserId(), dto));
    }

    /**
     * 版本历史列表（倒序）。
     */
    @GetMapping("/{tripId}/versions")
    public Result<List<TripVersionVO>> listVersions(@PathVariable Long tripId) {
        return Result.success(tripVersionService.listVersions(tripId, UserContext.getUserId()));
    }

    /**
     * 单版本详情（含快照与改动清单）。
     */
    @GetMapping("/{tripId}/versions/{versionNo}")
    public Result<TripVersionDetailVO> versionDetail(@PathVariable Long tripId,
                                                     @PathVariable Integer versionNo) {
        return Result.success(tripVersionService.versionDetail(tripId, UserContext.getUserId(), versionNo));
    }

    /**
     * 两版本并排 diff：从 {fromVersion} 到 target。
     */
    @GetMapping("/{tripId}/versions/{fromVersion}/diff")
    public Result<TripDiffVO> diff(@PathVariable Long tripId,
                                   @PathVariable Integer fromVersion,
                                   @RequestParam("target") Integer toVersion) {
        return Result.success(tripVersionService.diff(tripId, UserContext.getUserId(), fromVersion, toVersion));
    }
}
