package com.travel.platform.controller;

import com.travel.platform.common.Result;
import com.travel.platform.common.UserContext;
import com.travel.platform.dto.RollbackRejectDTO;
import com.travel.platform.dto.RollbackRequestDTO;
import com.travel.platform.service.RollbackService;
import com.travel.platform.vo.RollbackRequestVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 回滚申请接口（P3 模块 D · T3.8）。均需登录。
 * 申请 = 团主/正式成员；同意/驳回 = 团主；列表成员可读。
 */
@RestController
@RequestMapping("/api")
public class RollbackController {

    private final RollbackService rollbackService;

    public RollbackController(RollbackService rollbackService) {
        this.rollbackService = rollbackService;
    }

    /**
     * 提交回滚申请（团主/正式成员）。
     */
    @PostMapping("/trip/{tripId}/version/{versionId}/rollback-request")
    public Result<RollbackRequestVO> submit(@PathVariable Long tripId,
                                            @PathVariable Long versionId,
                                            @Valid @RequestBody RollbackRequestDTO dto) {
        return Result.success(rollbackService.submit(tripId, UserContext.getUserId(), versionId, dto));
    }

    /**
     * 回滚申请列表（成员可读）。
     */
    @GetMapping("/trip/{tripId}/rollback-requests")
    public Result<List<RollbackRequestVO>> list(@PathVariable Long tripId) {
        return Result.success(rollbackService.listRequests(tripId, UserContext.getUserId()));
    }

    /**
     * 同意回滚（团主），并执行回滚生成新版本。
     */
    @PostMapping("/rollback/{requestId}/approve")
    public Result<RollbackRequestVO> approve(@PathVariable Long requestId) {
        return Result.success(rollbackService.approve(requestId, UserContext.getUserId()));
    }

    /**
     * 驳回回滚（团主，附理由）。
     */
    @PostMapping("/rollback/{requestId}/reject")
    public Result<Void> reject(@PathVariable Long requestId,
                               @Valid @RequestBody RollbackRejectDTO dto) {
        rollbackService.reject(requestId, UserContext.getUserId(), dto);
        return Result.success();
    }
}
