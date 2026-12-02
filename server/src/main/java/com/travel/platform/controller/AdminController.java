package com.travel.platform.controller;

import com.travel.platform.common.Result;
import com.travel.platform.dto.LoginDTO;
import com.travel.platform.dto.RejectDTO;
import com.travel.platform.service.AdminService;
import com.travel.platform.vo.LoginVO;
import com.travel.platform.vo.RecruitAuditVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 后台管理接口（/admin 前缀，独立于 /api）。
 * 登录游客可访问；其余接口由 AdminInterceptor 校验 role=admin。
 */
@RestController
@RequestMapping("/admin")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    /**
     * 管理员登录（游客可访问，已在拦截器白名单）。
     */
    @PostMapping("/login")
    public Result<LoginVO> login(@Valid @RequestBody LoginDTO dto) {
        return Result.success(adminService.login(dto));
    }

    /**
     * 待审核招募列表（附带自动体检）。管理员。
     */
    @GetMapping("/recruit/pending")
    public Result<List<RecruitAuditVO>> pendingList() {
        return Result.success(adminService.pendingList());
    }

    /**
     * 审核通过：pending → recruiting。管理员。
     */
    @PostMapping("/recruit/{id}/approve")
    public Result<Void> approve(@PathVariable Long id) {
        adminService.approve(id);
        return Result.success();
    }

    /**
     * 审核驳回：pending → draft + 驳回理由。管理员。
     */
    @PostMapping("/recruit/{id}/reject")
    public Result<Void> reject(@PathVariable Long id, @Valid @RequestBody RejectDTO dto) {
        adminService.reject(id, dto.getReason());
        return Result.success();
    }
}
