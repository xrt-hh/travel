package com.travel.platform.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.travel.platform.common.Result;
import com.travel.platform.common.UserContext;
import com.travel.platform.dto.RejectDTO;
import com.travel.platform.service.ApplicationService;
import com.travel.platform.vo.ApplicationVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 报名审批接口（/api/application 前缀）。均需登录。
 */
@RestController
@RequestMapping("/api/application")
public class ApplicationController {

    private final ApplicationService applicationService;

    public ApplicationController(ApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    /**
     * 审批通过（团主）：正式成员未满进正式成员，已满进候补。事务 + 悲观锁 + 唯一约束。
     */
    @PostMapping("/{id}/approve")
    public Result<Void> approve(@PathVariable Long id) {
        applicationService.approve(UserContext.getUserId(), id);
        return Result.success();
    }

    /**
     * 审批拒绝（团主，附理由）。
     */
    @PostMapping("/{id}/reject")
    public Result<Void> reject(@PathVariable Long id, @Valid @RequestBody RejectDTO dto) {
        applicationService.reject(UserContext.getUserId(), id, dto.getReason());
        return Result.success();
    }

    /**
     * 我的申请（登录）：按申请时间倒序，含招募标题、状态、候补名次。
     */
    @GetMapping("/mine")
    public Result<Page<ApplicationVO>> mine(
            @RequestParam(defaultValue = "1") long pageNum,
            @RequestParam(defaultValue = "20") long pageSize) {
        return Result.success(applicationService.myApplications(UserContext.getUserId(), pageNum, pageSize));
    }
}
