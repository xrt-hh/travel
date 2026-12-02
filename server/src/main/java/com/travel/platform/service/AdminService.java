package com.travel.platform.service;

import com.travel.platform.dto.LoginDTO;
import com.travel.platform.vo.LoginVO;
import com.travel.platform.vo.RecruitAuditVO;

import java.util.List;

/**
 * 管理员服务：后台登录 + 招募审核（只审形式项）。
 */
public interface AdminService {

    /**
     * 管理员登录：校验手机号+密码，且角色必须为 admin，返回带 role 的 token。
     *
     * @param dto 登录入参
     * @return token + 用户信息
     */
    LoginVO login(LoginDTO dto);

    /**
     * 待审核列表：status=pending，附带自动体检问题清单。
     */
    List<RecruitAuditVO> pendingList();

    /**
     * 审核通过：pending → recruiting。
     *
     * @param recruitId 招募 id
     */
    void approve(Long recruitId);

    /**
     * 审核驳回：pending → draft，写驳回理由。
     *
     * @param recruitId 招募 id
     * @param reason    驳回理由（必填）
     */
    void reject(Long recruitId, String reason);
}
