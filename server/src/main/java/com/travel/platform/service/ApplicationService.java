package com.travel.platform.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.travel.platform.dto.ApplyDTO;
import com.travel.platform.vo.ApplicationVO;
import com.travel.platform.vo.MemberVO;

import java.util.List;

/**
 * 报名审批服务：报名申请、团主审批（名额控制 + 候补队列）、成员列表。
 */
public interface ApplicationService {

    /**
     * 报名：必填申请理由（50 字内）+ 选填补充。仅 recruiting 招募可报名，团主不能报名自己的招募。
     *
     * @param userId    申请人 id
     * @param recruitId 招募 id
     * @param dto       申请理由 + 补充
     */
    void apply(Long userId, Long recruitId, ApplyDTO dto);

    /**
     * 申请列表（团主视角）：资料卡 + 留言 + 候补名次。
     *
     * @param ownerId   操作者 id（需为团主）
     * @param recruitId 招募 id
     */
    List<ApplicationVO> applications(Long ownerId, Long recruitId);

    /**
     * 审批通过（事务 + 悲观锁 + 唯一约束）：正式成员未满 → 进正式成员；已满 → 进候补。
     *
     * @param ownerId       操作者 id（需为团主）
     * @param applicationId 申请 id
     */
    void approve(Long ownerId, Long applicationId);

    /**
     * 审批拒绝（附理由）。
     *
     * @param ownerId       操作者 id（需为团主）
     * @param applicationId 申请 id
     * @param reason        拒绝理由
     */
    void reject(Long ownerId, Long applicationId, String reason);

    /**
     * 我的申请：按申请时间倒序，含招募标题、状态、候补名次。
     *
     * @param userId   申请人 id
     * @param pageNum  页码
     * @param pageSize 每页条数
     */
    Page<ApplicationVO> myApplications(Long userId, long pageNum, long pageSize);

    /**
     * 成员列表：正式成员 + 候补（含名次），团主在前。
     *
     * @param recruitId 招募 id
     */
    List<MemberVO> members(Long recruitId);
}
