package com.travel.platform.controller;

import com.travel.platform.common.Result;
import com.travel.platform.common.UserContext;
import com.travel.platform.dto.AcquireLockDTO;
import com.travel.platform.service.EditLockService;
import com.travel.platform.vo.EditLockVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 编辑锁接口（P3 模块 C）。均需登录。
 * 获取/续期/释放 = 编辑权限（团主/正式成员）；查询占用 = 成员可读。
 */
@RestController
@RequestMapping("/api/trip")
public class EditLockController {

    private final EditLockService editLockService;

    public EditLockController(EditLockService editLockService) {
        this.editLockService = editLockService;
    }

    /**
     * 获取编辑锁（团主/正式成员）。
     */
    @PostMapping("/{tripId}/lock")
    public Result<EditLockVO> acquire(@PathVariable Long tripId, @Valid @RequestBody AcquireLockDTO dto) {
        return Result.success(editLockService.acquire(tripId, UserContext.getUserId(), dto));
    }

    /**
     * 心跳续期（持锁者本人）。
     */
    @PutMapping("/{tripId}/lock/{lockId}")
    public Result<EditLockVO> heartbeat(@PathVariable Long tripId, @PathVariable Long lockId) {
        return Result.success(editLockService.heartbeat(tripId, UserContext.getUserId(), lockId));
    }

    /**
     * 释放锁（持锁者本人）。
     */
    @DeleteMapping("/{tripId}/lock/{lockId}")
    public Result<Void> release(@PathVariable Long tripId, @PathVariable Long lockId) {
        editLockService.release(tripId, UserContext.getUserId(), lockId);
        return Result.success();
    }

    /**
     * 查询某天各时段的有效占用（成员可读）。
     */
    @GetMapping("/{tripId}/locks")
    public Result<List<EditLockVO>> listLocks(@PathVariable Long tripId,
                                              @RequestParam(value = "dayId", required = false) Long dayId) {
        return Result.success(editLockService.listLocks(tripId, UserContext.getUserId(), dayId));
    }
}
