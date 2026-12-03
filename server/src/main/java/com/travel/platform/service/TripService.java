package com.travel.platform.service;

import com.travel.platform.dto.ReorderDTO;
import com.travel.platform.dto.TripDayDTO;
import com.travel.platform.dto.TripItemDTO;
import com.travel.platform.vo.TripDayVO;
import com.travel.platform.vo.TripItemVO;
import com.travel.platform.vo.TripVO;

/**
 * 行程服务（P3 行程共建 · 模块 A）。
 * 成团触发 + 行程初始化 + 详情 + 天/地点项 CRUD + 排序。
 */
public interface TripService {

    /**
     * 成团触发：招募 waiting → formed 并生成行程（幂等：已有行程直接返回）。
     * 有草案则解析草案生成 trip_day + trip_item；无草案则按 recruit.days 建空天。
     *
     * @param recruitId 招募 id
     * @return 生成后的行程详情
     */
    TripVO formTrip(Long recruitId);

    /**
     * 行程详情（团主 / 成员 / 候补可读）。
     */
    TripVO detail(Long tripId, Long userId);

    /**
     * 按招募查行程（供招募详情页跳转到行程）。团主 / 成员 / 候补可读。
     */
    TripVO detailByRecruit(Long recruitId, Long userId);

    /**
     * 新增一天（团主）。day_index 自动分配为当前最大 + 1。
     */
    TripDayVO addDay(Long tripId, Long userId, TripDayDTO dto);

    /**
     * 修改某天标题/备注（团主）。
     */
    TripDayVO updateDay(Long tripId, Long userId, Long dayId, TripDayDTO dto);

    /**
     * 删除某天（团主，至少保留 1 天），并级联删除当日地点项。
     */
    void deleteDay(Long tripId, Long userId, Long dayId);

    /**
     * 新增地点项（团主）。
     */
    TripItemVO addItem(Long tripId, Long userId, TripItemDTO dto);

    /**
     * 修改地点项（团主）。
     */
    TripItemVO updateItem(Long tripId, Long userId, Long itemId, TripItemDTO dto);

    /**
     * 删除地点项（团主）。
     */
    void deleteItem(Long tripId, Long userId, Long itemId);

    /**
     * 地点项排序（团主，当日内拖拽排序持久化）。
     */
    void reorderItems(Long tripId, Long userId, ReorderDTO dto);
}
