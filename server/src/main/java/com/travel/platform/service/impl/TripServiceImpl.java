package com.travel.platform.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.travel.platform.common.BusinessException;
import com.travel.platform.common.ResultCode;
import com.travel.platform.dto.ReorderDTO;
import com.travel.platform.dto.TripDayDTO;
import com.travel.platform.dto.TripItemDTO;
import com.travel.platform.entity.EditLock;
import com.travel.platform.entity.Place;
import com.travel.platform.entity.Recruit;
import com.travel.platform.entity.Trip;
import com.travel.platform.entity.TripDay;
import com.travel.platform.entity.TripItem;
import com.travel.platform.entity.Vote;
import com.travel.platform.mapper.EditLockMapper;
import com.travel.platform.mapper.PlaceMapper;
import com.travel.platform.mapper.RecruitMapper;
import com.travel.platform.mapper.TripDayMapper;
import com.travel.platform.mapper.TripItemMapper;
import com.travel.platform.mapper.TripMapper;
import com.travel.platform.mapper.VoteMapper;
import com.travel.platform.service.EditLockService;
import com.travel.platform.service.TripAccess;
import com.travel.platform.service.TripService;
import com.travel.platform.service.TripVersionService;
import com.travel.platform.vo.TripDayVO;
import com.travel.platform.vo.TripItemVO;
import com.travel.platform.vo.TripVO;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 行程服务实现（P3 模块 A + 模块 B/C 联动）。
 * 成团流转由 {@code TripFormedTask} 定时任务调用 {@link #formTrip(Long)} 完成：
 * waiting → formed 并生成行程；有草案解析草案，无草案按 recruit.days 建空天。
 * 编辑接口（天/地点项 CRUD + 排序）：团主 / 正式成员可操作；成员/候补可读详情。
 * 成团时初始化版本 v1（{@link TripVersionService}）；地点项增改时做过期兜底锁校验。
 */
@Service
public class TripServiceImpl implements TripService {

    private final TripMapper tripMapper;
    private final TripDayMapper tripDayMapper;
    private final TripItemMapper tripItemMapper;
    private final RecruitMapper recruitMapper;
    private final PlaceMapper placeMapper;
    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;
    private final TripAccess tripAccess;
    private final TripVersionService tripVersionService;
    private final EditLockMapper editLockMapper;
    private final VoteMapper voteMapper;

    public TripServiceImpl(TripMapper tripMapper, TripDayMapper tripDayMapper,
                           TripItemMapper tripItemMapper, RecruitMapper recruitMapper,
                           PlaceMapper placeMapper,
                           JdbcTemplate jdbcTemplate, ObjectMapper objectMapper,
                           TripAccess tripAccess, TripVersionService tripVersionService,
                           EditLockMapper editLockMapper, VoteMapper voteMapper) {
        this.tripMapper = tripMapper;
        this.tripDayMapper = tripDayMapper;
        this.tripItemMapper = tripItemMapper;
        this.recruitMapper = recruitMapper;
        this.placeMapper = placeMapper;
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
        this.tripAccess = tripAccess;
        this.tripVersionService = tripVersionService;
        this.editLockMapper = editLockMapper;
        this.voteMapper = voteMapper;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TripVO formTrip(Long recruitId) {
        // 幂等：已有行程直接返回
        Trip existing = tripMapper.selectOne(new LambdaQueryWrapper<Trip>()
                .eq(Trip::getRecruitId, recruitId));
        if (existing != null) {
            return buildTripVO(existing);
        }
        Recruit recruit = recruitMapper.selectById(recruitId);
        if (recruit == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        // 仅 waiting（正常待触发）/ formed（兜底：已转 formed 但行程缺失）可生成行程
        if (!"waiting".equals(recruit.getStatus()) && !"formed".equals(recruit.getStatus())) {
            throw new BusinessException("该招募当前状态不可成团");
        }
        recruit.setStatus("formed");
        recruitMapper.updateById(recruit);

        Trip trip = new Trip();
        trip.setRecruitId(recruitId);
        trip.setTitle(recruit.getTitle());
        trip.setStatus("not_started");
        trip.setVersionSeq(0);
        tripMapper.insert(trip);

        initDays(trip, recruit);
        tripVersionService.initFirstVersion(trip, recruit.getOwnerId(), null);
        return buildTripVO(trip);
    }

    @Override
    public TripVO detail(Long tripId, Long userId) {
        Trip trip = tripMapper.selectById(tripId);
        if (trip == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        requireReadable(trip, userId);
        return buildTripVO(trip);
    }

    @Override
    public TripVO detailByRecruit(Long recruitId, Long userId) {
        Trip trip = tripMapper.selectOne(new LambdaQueryWrapper<Trip>()
                .eq(Trip::getRecruitId, recruitId));
        if (trip == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        requireReadable(trip, userId);
        return buildTripVO(trip);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TripDayVO addDay(Long tripId, Long userId, TripDayDTO dto) {
        Trip trip = requireOwner(tripId, userId);
        int dayIndex = nextDayIndex(tripId);
        TripDay day = insertDay(tripId, dayIndex, dto.getTitle(), dto.getRemark());
        TripDayVO vo = new TripDayVO();
        vo.setId(day.getId());
        vo.setDayIndex(day.getDayIndex());
        vo.setTitle(day.getTitle());
        vo.setRemark(day.getRemark());
        vo.setSortOrder(day.getSortOrder());
        vo.setItems(List.of());
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TripDayVO updateDay(Long tripId, Long userId, Long dayId, TripDayDTO dto) {
        requireOwner(tripId, userId);
        TripDay day = requireDay(tripId, dayId);
        day.setTitle(dto.getTitle());
        day.setRemark(dto.getRemark());
        tripDayMapper.updateById(day);
        TripDayVO vo = new TripDayVO();
        vo.setId(day.getId());
        vo.setDayIndex(day.getDayIndex());
        vo.setTitle(day.getTitle());
        vo.setRemark(day.getRemark());
        vo.setSortOrder(day.getSortOrder());
        vo.setItems(loadItems(day.getId()));
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteDay(Long tripId, Long userId, Long dayId) {
        requireOwner(tripId, userId);
        TripDay day = requireDay(tripId, dayId);
        Long cnt = tripDayMapper.selectCount(new LambdaQueryWrapper<TripDay>()
                .eq(TripDay::getTripId, tripId));
        if (cnt != null && cnt <= 1) {
            throw new BusinessException("至少保留 1 天，无法删除");
        }
        // 级联删除当日地点项
        tripItemMapper.delete(new LambdaQueryWrapper<TripItem>()
                .eq(TripItem::getDayId, dayId));
        tripDayMapper.deleteById(dayId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TripItemVO addItem(Long tripId, Long userId, TripItemDTO dto) {
        requireOwner(tripId, userId);
        if (dto.getDayId() == null) {
            throw new BusinessException("所属天不能为空");
        }
        requireDay(tripId, dto.getDayId());
        assertDayNotFrozen(tripId, dto.getDayId());
        assertSlotFree(tripId, dto.getDayId(), userId, EditLockService.slot(dto.getStartTime(), dto.getEndTime()));
        TripItem item = new TripItem();
        item.setTripId(tripId);
        item.setDayId(dto.getDayId());
        item.setPlaceId(dto.getPlaceId());
        item.setName(dto.getName());
        item.setItemType(normalizeItemType(dto.getItemType()));
        item.setStartTime(dto.getStartTime());
        item.setEndTime(dto.getEndTime());
        item.setRemark(dto.getRemark());
        item.setCost(dto.getCost());
        item.setSource(dto.getPlaceId() != null ? "library" : "custom");
        item.setSortOrder(nextItemSort(dto.getDayId()));
        tripItemMapper.insert(item);
        return toItemVO(item);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TripItemVO updateItem(Long tripId, Long userId, Long itemId, TripItemDTO dto) {
        requireOwner(tripId, userId);
        TripItem item = tripItemMapper.selectById(itemId);
        if (item == null || !item.getTripId().equals(tripId)) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        assertDayNotFrozen(tripId, item.getDayId());
        assertSlotFree(tripId, item.getDayId(), userId, EditLockService.slot(dto.getStartTime(), dto.getEndTime()));
        // 全量覆盖（前端编辑时传完整对象）
        item.setPlaceId(dto.getPlaceId());
        item.setName(dto.getName());
        item.setItemType(normalizeItemType(dto.getItemType()));
        item.setStartTime(dto.getStartTime());
        item.setEndTime(dto.getEndTime());
        item.setRemark(dto.getRemark());
        item.setCost(dto.getCost());
        item.setSource(dto.getPlaceId() != null ? "library" : "custom");
        tripItemMapper.updateById(item);
        return toItemVO(item);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteItem(Long tripId, Long userId, Long itemId) {
        requireOwner(tripId, userId);
        TripItem item = tripItemMapper.selectById(itemId);
        if (item == null || !item.getTripId().equals(tripId)) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        assertDayNotFrozen(tripId, item.getDayId());
        tripItemMapper.deleteById(itemId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void reorderItems(Long tripId, Long userId, ReorderDTO dto) {
        requireOwner(tripId, userId);
        if (dto.getItemIds() == null || dto.getItemIds().isEmpty()) {
            return;
        }
        List<TripItem> items = tripItemMapper.selectList(new LambdaQueryWrapper<TripItem>()
                .eq(TripItem::getDayId, dto.getDayId()));
        if (items.size() != dto.getItemIds().size()) {
            throw new BusinessException("排序列表与当天地点项数量不一致");
        }
        Map<Long, TripItem> map = items.stream()
                .collect(Collectors.toMap(TripItem::getId, Function.identity()));
        int sort = 0;
        for (Long id : dto.getItemIds()) {
            TripItem item = map.get(id);
            if (item == null) {
                throw new BusinessException("存在不属于该天的地点项");
            }
            item.setSortOrder(sort++);
            tripItemMapper.updateById(item);
        }
    }

    // ==================== 私有辅助 ====================

    /** 解析草案初始化天与地点项；无草案则按 recruit.days 建空天。 */
    private void initDays(Trip trip, Recruit recruit) {
        JsonNode daysNode = null;
        Object draft = recruit.getDraftItinerary();
        if (draft != null) {
            JsonNode root = objectMapper.valueToTree(draft);
            if (root != null && root.isObject()) {
                daysNode = root.get("days");
            }
        }
        if (daysNode == null || !daysNode.isArray() || daysNode.isEmpty()) {
            int days = recruit.getDays() == null || recruit.getDays() < 1 ? 1 : recruit.getDays();
            for (int i = 1; i <= days; i++) {
                insertDay(trip.getId(), i, "Day" + i, null);
            }
            return;
        }
        int dayIndex = 0;
        for (JsonNode day : daysNode) {
            dayIndex++;
            String title = day.has("title") ? day.get("title").asText(null) : "Day" + dayIndex;
            String remark = day.has("remark") ? day.get("remark").asText(null) : null;
            TripDay d = insertDay(trip.getId(), dayIndex, title, remark);
            JsonNode items = day.get("items");
            if (items != null && items.isArray()) {
                int sort = 0;
                for (JsonNode item : items) {
                    TripItem it = new TripItem();
                    it.setTripId(trip.getId());
                    it.setDayId(d.getId());
                    it.setName(item.has("name") ? item.get("name").asText("") : "");
                    it.setItemType(item.has("itemType") ? item.get("itemType").asText("other") : "other");
                    it.setRemark(item.has("remark") ? item.get("remark").asText(null) : null);
                    it.setSortOrder(sort++);
                    it.setSource("custom");
                    tripItemMapper.insert(it);
                }
            }
        }
    }

    private TripDay insertDay(Long tripId, int dayIndex, String title, String remark) {
        TripDay day = new TripDay();
        day.setTripId(tripId);
        day.setDayIndex(dayIndex);
        day.setTitle(title);
        day.setRemark(remark);
        day.setSortOrder(dayIndex);
        tripDayMapper.insert(day);
        return day;
    }

    private int nextDayIndex(Long tripId) {
        Integer max = jdbcTemplate.queryForObject(
                "SELECT COALESCE(MAX(day_index), 0) FROM trip_day WHERE trip_id = ?",
                Integer.class, tripId);
        return (max == null ? 0 : max) + 1;
    }

    private int nextItemSort(Long dayId) {
        Integer max = jdbcTemplate.queryForObject(
                "SELECT COALESCE(MAX(sort_order), -1) FROM trip_item WHERE day_id = ?",
                Integer.class, dayId);
        return (max == null ? -1 : max) + 1;
    }

    private String normalizeItemType(String itemType) {
        if (itemType == null || itemType.isBlank()) {
            return "other";
        }
        return switch (itemType) {
            case "traffic", "hotel", "meal", "spot", "other" -> itemType;
            default -> "other";
        };
    }

    private Trip requireOwner(Long tripId, Long userId) {
        return tripAccess.requireEditor(tripId, userId);
    }

    private void requireReadable(Trip trip, Long userId) {
        tripAccess.requireReadable(trip, userId);
    }

    /**
     * 地点项增改的过期兜底锁校验：目标时段若被他人未过期锁占用则拦截。
     */
    private void assertSlotFree(Long tripId, Long dayId, Long userId, String timeSlot) {
        List<EditLock> locks = editLockMapper.selectList(new LambdaQueryWrapper<EditLock>()
                .eq(EditLock::getTripId, tripId)
                .eq(EditLock::getDayId, dayId)
                .eq(EditLock::getTimeSlot, timeSlot)
                .gt(EditLock::getExpireTime, LocalDateTime.now()));
        for (EditLock lock : locks) {
            if (!lock.getUserId().equals(userId)) {
                throw new BusinessException(409, "该时段正被其他成员编辑，请稍后再试");
            }
        }
    }

    /**
     * 投票冻结校验：该天存在进行中的投票（待批准/投票中）时，地点项不可增删改。
     */
    private void assertDayNotFrozen(Long tripId, Long dayId) {
        Long cnt = voteMapper.selectCount(new LambdaQueryWrapper<Vote>()
                .eq(Vote::getTripId, tripId)
                .eq(Vote::getDayId, dayId)
                .in(Vote::getStatus, "pending_approval", "voting"));
        if (cnt != null && cnt > 0) {
            throw new BusinessException("该天有进行中的投票，暂不可编辑地点项");
        }
    }

    private TripDay requireDay(Long tripId, Long dayId) {
        TripDay day = tripDayMapper.selectById(dayId);
        if (day == null || !day.getTripId().equals(tripId)) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        return day;
    }

    private TripVO buildTripVO(Trip trip) {
        TripVO vo = new TripVO();
        vo.setId(trip.getId());
        vo.setRecruitId(trip.getRecruitId());
        vo.setTitle(trip.getTitle());
        vo.setStatus(trip.getStatus());
        vo.setVersionSeq(trip.getVersionSeq());
        vo.setCreatedAt(trip.getCreatedAt());

        List<TripDay> days = tripDayMapper.selectList(new LambdaQueryWrapper<TripDay>()
                .eq(TripDay::getTripId, trip.getId())
                .orderByAsc(TripDay::getDayIndex));
        List<TripDayVO> dayVOs = new ArrayList<>();
        for (TripDay day : days) {
            TripDayVO dv = new TripDayVO();
            dv.setId(day.getId());
            dv.setDayIndex(day.getDayIndex());
            dv.setTitle(day.getTitle());
            dv.setRemark(day.getRemark());
            dv.setSortOrder(day.getSortOrder());
            dv.setItems(loadItems(day.getId()));
            dayVOs.add(dv);
        }
        vo.setDays(dayVOs);
        return vo;
    }

    private List<TripItemVO> loadItems(Long dayId) {
        List<TripItem> items = tripItemMapper.selectList(new LambdaQueryWrapper<TripItem>()
                .eq(TripItem::getDayId, dayId)
                .orderByAsc(TripItem::getSortOrder)
                .orderByAsc(TripItem::getId));
        return items.stream().map(this::toItemVO).collect(Collectors.toList());
    }

    private TripItemVO toItemVO(TripItem item) {
        TripItemVO vo = new TripItemVO();
        vo.setId(item.getId());
        vo.setDayId(item.getDayId());
        vo.setPlaceId(item.getPlaceId());
        if (item.getPlaceId() != null) {
            Place p = placeMapper.selectById(item.getPlaceId());
            vo.setPlaceName(p == null ? null : p.getName());
        }
        vo.setName(item.getName());
        vo.setItemType(item.getItemType());
        vo.setStartTime(item.getStartTime());
        vo.setEndTime(item.getEndTime());
        vo.setRemark(item.getRemark());
        vo.setCost(item.getCost());
        vo.setSortOrder(item.getSortOrder());
        vo.setSource(item.getSource());
        return vo;
    }
}
