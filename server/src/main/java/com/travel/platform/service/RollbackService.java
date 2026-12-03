package com.travel.platform.service;

import com.travel.platform.dto.RollbackRejectDTO;
import com.travel.platform.dto.RollbackRequestDTO;
import com.travel.platform.vo.RollbackRequestVO;

import java.util.List;

/**
 * 回滚申请服务（P3 模块 D · T3.8）。
 * 成员/团主申请，团主同意或驳回，48 小时过期；同意即执行回滚并生成新版本。
 */
public interface RollbackService {

    /**
     * 提交回滚申请（团主 / 正式成员）。目标版本必须属于该行程。
     */
    RollbackRequestVO submit(Long tripId, Long userId, Long versionId, RollbackRequestDTO dto);

    /**
     * 回滚申请列表（团主 / 成员 / 候补可读），时间倒序。
     */
    List<RollbackRequestVO> listRequests(Long tripId, Long userId);

    /**
     * 同意回滚（团主）：执行回滚并生成新版本，不删历史。
     */
    RollbackRequestVO approve(Long requestId, Long ownerId);

    /**
     * 驳回回滚（团主，附理由）。
     */
    void reject(Long requestId, Long ownerId, RollbackRejectDTO dto);
}
