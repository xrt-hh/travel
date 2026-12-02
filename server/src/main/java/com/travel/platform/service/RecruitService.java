package com.travel.platform.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.travel.platform.dto.RecruitCreateDTO;
import com.travel.platform.dto.RecruitListDTO;
import com.travel.platform.vo.RecruitListVO;
import com.travel.platform.vo.RecruitVO;

/**
 * 招募服务。
 */
public interface RecruitService {

    /**
     * 发布招募（普通 / 探索式两套表单）。
     *
     * @param ownerId 团主 id（当前登录用户）
     * @param dto     创建入参
     * @return 创建后的招募
     */
    RecruitVO create(Long ownerId, RecruitCreateDTO dto);

    /**
     * 招募列表：6 维度筛选 + 3 排序 + 搜索（不搜目的地）+ 分页。游客可读。
     *
     * @param dto 查询条件
     * @return 分页结果（探索式未揭晓自动脱敏，卡片含标签名与成员统计）
     */
    Page<RecruitListVO> list(RecruitListDTO dto);

    /**
     * 招募详情（游客可读，探索式未揭晓自动脱敏，浏览量 +1）。
     *
     * @param id            招募 id
     * @param currentUserId 当前登录用户 id（游客为 null），用于回填收藏状态
     * @return 脱敏后的招募（不存在抛 404）
     */
    RecruitVO getDetail(Long id, Long currentUserId);

    /**
     * 收藏招募（幂等：已收藏则忽略，唯一约束兜底）。
     *
     * @param userId    当前登录用户 id
     * @param recruitId 招募 id
     */
    void favorite(Long userId, Long recruitId);

    /**
     * 取消收藏（幂等：不存在则忽略）。
     *
     * @param userId    当前登录用户 id
     * @param recruitId 招募 id
     */
    void unfavorite(Long userId, Long recruitId);

    /**
     * 我的收藏列表：按收藏时间倒序，复用列表卡片 VO（探索式未揭晓自动脱敏）。
     *
     * @param userId   当前登录用户 id
     * @param pageNum  页码
     * @param pageSize 每页条数
     * @return 分页结果
     */
    Page<RecruitListVO> favorites(Long userId, long pageNum, long pageSize);

    /**
     * 我发布的：团主查看本人发布的全部招募（所有状态，时间倒序，不脱敏）。
     *
     * @param ownerId  当前登录用户 id
     * @param pageNum  页码
     * @param pageSize 每页条数
     * @return 分页结果
     */
    Page<RecruitListVO> mine(Long ownerId, long pageNum, long pageSize);

    /**
     * 提交审核：draft → pending。仅团主，且招募截止时间未过。
     *
     * @param operatorId 操作者 id（当前登录用户）
     * @param id         招募 id
     * @return 更新后的招募（完整，不脱敏）
     */
    RecruitVO submit(Long operatorId, Long id);

    /**
     * 取消招募：pending/recruiting → cancelled（记录保留，逻辑不删）。仅团主。
     *
     * @param operatorId 操作者 id
     * @param id         招募 id
     * @return 更新后的招募
     */
    RecruitVO cancel(Long operatorId, Long id);

    /**
     * 删除草稿：仅 draft 状态可逻辑删除。仅团主。
     *
     * @param operatorId 操作者 id
     * @param id         招募 id
     */
    void deleteDraft(Long operatorId, Long id);
}
