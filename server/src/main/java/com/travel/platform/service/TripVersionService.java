package com.travel.platform.service;

import com.travel.platform.dto.SaveVersionDTO;
import com.travel.platform.entity.Trip;
import com.travel.platform.vo.TripDiffVO;
import com.travel.platform.vo.TripVersionDetailVO;
import com.travel.platform.vo.TripVersionVO;

import java.util.List;

/**
 * 行程版本服务（P3 模块 B）。
 * 版本只追加、永不修改删除；提供保存版本、历史列表、单版详情与并排 diff。
 */
public interface TripVersionService {

    /**
     * 保存当前行程为新版本（团主 / 正式成员）。
     * 快照当前行程，version_seq + 1，current_version_id 更新，并对比上一版本生成改动清单。
     */
    TripVersionVO saveVersion(Long tripId, Long userId, SaveVersionDTO dto);

    /**
     * 版本历史列表（团主 / 成员 / 候补可读），按版本号倒序。
     */
    List<TripVersionVO> listVersions(Long tripId, Long userId);

    /**
     * 单版本详情（含快照与改动清单）。
     */
    TripVersionDetailVO versionDetail(Long tripId, Long userId, Integer versionNo);

    /**
     * 两版本并排 diff（字段级标记）。
     */
    TripDiffVO diff(Long tripId, Long userId, Integer fromVersion, Integer toVersion);

    /**
     * 成团时初始化 v1（幂等：已有版本则不重复生成）。
     * 由 TripService.formTrip 调用，editor 为团主。
     */
    void initFirstVersion(Trip trip, Long editorId, String editorName);

    /**
     * 按版本快照重建行程（清空当前天与地点项后按快照重建）。
     * 供回滚执行调用，纯数据操作、不校验权限。
     */
    void restoreFromSnapshot(Long tripId, String snapshot);

    /**
     * 生成回滚版本：快照当前行程并追加为新版本，rollback_from 指向源版本号。
     * 回滚只追加新版本、不删历史。调用方须已校验团主权限（内部会再次 requireEditor）。
     */
    TripVersionVO saveRollbackVersion(Long tripId, Long userId, Integer fromVersionNo);
}
