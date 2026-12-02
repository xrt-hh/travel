package com.travel.platform.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.travel.platform.common.Result;
import com.travel.platform.common.UserContext;
import com.travel.platform.dto.ApplyDTO;
import com.travel.platform.dto.RecruitCreateDTO;
import com.travel.platform.dto.RecruitListDTO;
import com.travel.platform.service.ApplicationService;
import com.travel.platform.service.RecruitService;
import com.travel.platform.vo.ApplicationVO;
import com.travel.platform.vo.MemberVO;
import com.travel.platform.vo.RecruitListVO;
import com.travel.platform.vo.RecruitVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 招募接口。
 */
@RestController
@RequestMapping("/api/recruit")
public class RecruitController {

    private final RecruitService recruitService;
    private final ApplicationService applicationService;

    public RecruitController(RecruitService recruitService, ApplicationService applicationService) {
        this.recruitService = recruitService;
        this.applicationService = applicationService;
    }

    /**
     * 发布招募（普通 / 探索式两套表单）。登录态，团主为当前登录用户。
     */
    @PostMapping
    public Result<RecruitVO> create(@Valid @RequestBody RecruitCreateDTO dto) {
        return Result.success(recruitService.create(UserContext.getUserId(), dto));
    }

    /**
     * 招募列表。游客可读：6 维度筛选 + 3 排序 + 搜索（不搜目的地）+ 分页。
     */
    @GetMapping("/list")
    public Result<Page<RecruitListVO>> list(RecruitListDTO dto) {
        return Result.success(recruitService.list(dto));
    }

    /**
     * 招募详情。游客可读；探索式未揭晓自动脱敏（目的地/草案/封面不可见）。
     * 登录态回填收藏状态 favorited。
     */
    @GetMapping("/{id}")
    public Result<RecruitVO> detail(@PathVariable Long id) {
        return Result.success(recruitService.getDetail(id, UserContext.getUserId()));
    }

    /**
     * 收藏招募。登录态。
     */
    @PostMapping("/{id}/favorite")
    public Result<Void> favorite(@PathVariable Long id) {
        recruitService.favorite(UserContext.getUserId(), id);
        return Result.success();
    }

    /**
     * 取消收藏。登录态。
     */
    @DeleteMapping("/{id}/favorite")
    public Result<Void> unfavorite(@PathVariable Long id) {
        recruitService.unfavorite(UserContext.getUserId(), id);
        return Result.success();
    }

    /**
     * 我的收藏。登录态，按收藏时间倒序。
     */
    @GetMapping("/favorites")
    public Result<Page<RecruitListVO>> favorites(
            @RequestParam(defaultValue = "1") long pageNum,
            @RequestParam(defaultValue = "20") long pageSize) {
        return Result.success(recruitService.favorites(UserContext.getUserId(), pageNum, pageSize));
    }

    /**
     * 我发布的。登录态：团主查看本人发布的全部招募（所有状态，时间倒序，不脱敏）。
     */
    @GetMapping("/mine")
    public Result<Page<RecruitListVO>> mine(
            @RequestParam(defaultValue = "1") long pageNum,
            @RequestParam(defaultValue = "20") long pageSize) {
        return Result.success(recruitService.mine(UserContext.getUserId(), pageNum, pageSize));
    }

    /**
     * 提交审核：draft → pending。仅团主。
     */
    @PostMapping("/{id}/submit")
    public Result<RecruitVO> submit(@PathVariable Long id) {
        return Result.success(recruitService.submit(UserContext.getUserId(), id));
    }

    /**
     * 取消招募：pending/recruiting → cancelled（记录保留）。仅团主。
     */
    @PostMapping("/{id}/cancel")
    public Result<RecruitVO> cancel(@PathVariable Long id) {
        return Result.success(recruitService.cancel(UserContext.getUserId(), id));
    }

    /**
     * 删除草稿：仅 draft 状态可逻辑删除。仅团主。
     */
    @DeleteMapping("/{id}")
    public Result<Void> deleteDraft(@PathVariable Long id) {
        recruitService.deleteDraft(UserContext.getUserId(), id);
        return Result.success();
    }

    /**
     * 报名：必填申请理由 + 选填补充。仅 recruiting 招募可报名，登录态。
     */
    @PostMapping("/{id}/apply")
    public Result<Void> apply(@PathVariable Long id, @Valid @RequestBody ApplyDTO dto) {
        applicationService.apply(UserContext.getUserId(), id, dto);
        return Result.success();
    }

    /**
     * 申请列表（团主）：资料卡 + 留言 + 候补名次。
     */
    @GetMapping("/{id}/applications")
    public Result<List<ApplicationVO>> applications(@PathVariable Long id) {
        return Result.success(applicationService.applications(UserContext.getUserId(), id));
    }

    /**
     * 成员列表（登录）：正式成员 + 候补（含名次）。
     */
    @GetMapping("/{id}/members")
    public Result<List<MemberVO>> members(@PathVariable Long id) {
        return Result.success(applicationService.members(id));
    }
}
