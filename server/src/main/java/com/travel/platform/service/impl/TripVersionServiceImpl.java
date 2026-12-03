package com.travel.platform.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.travel.platform.common.BusinessException;
import com.travel.platform.common.ResultCode;
import com.travel.platform.dto.SaveVersionDTO;
import com.travel.platform.entity.Trip;
import com.travel.platform.entity.TripDay;
import com.travel.platform.entity.TripItem;
import com.travel.platform.entity.TripVersion;
import com.travel.platform.entity.User;
import com.travel.platform.mapper.TripDayMapper;
import com.travel.platform.mapper.TripItemMapper;
import com.travel.platform.mapper.TripMapper;
import com.travel.platform.mapper.TripVersionMapper;
import com.travel.platform.mapper.UserMapper;
import com.travel.platform.service.TripAccess;
import com.travel.platform.service.TripVersionService;
import com.travel.platform.vo.FieldChange;
import com.travel.platform.vo.TripDayDiff;
import com.travel.platform.vo.TripDiffVO;
import com.travel.platform.vo.TripItemDiff;
import com.travel.platform.vo.TripVersionDetailVO;
import com.travel.platform.vo.TripVersionVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeSet;

/**
 * 行程版本服务实现（P3 模块 B）。
 * 版本只追加、永不修改删除；快照为整份行程（天 + 地点项）的 JSON；
 * diff 按 dayIndex（天）与 name（地点项）对齐，逐字段标记。
 */
@Service
public class TripVersionServiceImpl implements TripVersionService {

    /** 天级对比字段 */
    private static final String[] DAY_FIELDS = {"title", "remark"};
    /** 地点项对比字段（name 为对齐键，不参与字段对比） */
    private static final String[] ITEM_FIELDS = {"itemType", "startTime", "endTime", "cost", "remark", "placeId"};

    private final TripMapper tripMapper;
    private final TripDayMapper tripDayMapper;
    private final TripItemMapper tripItemMapper;
    private final TripVersionMapper tripVersionMapper;
    private final UserMapper userMapper;
    private final TripAccess tripAccess;
    private final ObjectMapper objectMapper;

    public TripVersionServiceImpl(TripMapper tripMapper, TripDayMapper tripDayMapper,
                                  TripItemMapper tripItemMapper, TripVersionMapper tripVersionMapper,
                                  UserMapper userMapper, TripAccess tripAccess, ObjectMapper objectMapper) {
        this.tripMapper = tripMapper;
        this.tripDayMapper = tripDayMapper;
        this.tripItemMapper = tripItemMapper;
        this.tripVersionMapper = tripVersionMapper;
        this.userMapper = userMapper;
        this.tripAccess = tripAccess;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TripVersionVO saveVersion(Long tripId, Long userId, SaveVersionDTO dto) {
        String summary = (dto.getChangeSummary() == null || dto.getChangeSummary().isBlank())
                ? null : dto.getChangeSummary().trim();
        return appendVersion(tripId, userId, summary, null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TripVersionVO saveRollbackVersion(Long tripId, Long userId, Integer fromVersionNo) {
        return appendVersion(tripId, userId, "回滚至 v" + fromVersionNo, fromVersionNo);
    }

    /** 追加版本公共逻辑：快照 + 对比上一版生成改动清单 + 回写当前版本。 */
    private TripVersionVO appendVersion(Long tripId, Long userId, String summary, Integer rollbackFrom) {
        Trip trip = tripAccess.requireEditor(tripId, userId);
        int newVersionNo = trip.getVersionSeq() == null ? 1 : trip.getVersionSeq() + 1;
        String snapshot = snapshotTrip(tripId);

        String changeDetail = null;
        if (trip.getCurrentVersionId() != null) {
            TripVersion prev = tripVersionMapper.selectById(trip.getCurrentVersionId());
            if (prev != null && prev.getSnapshot() != null) {
                TripDiffVO diff = doDiff(prev.getSnapshot(), snapshot, prev.getVersionNo(), newVersionNo);
                changeDetail = toJson(diff);
            }
        }

        TripVersion v = new TripVersion();
        v.setTripId(tripId);
        v.setVersionNo(newVersionNo);
        v.setSnapshot(snapshot);
        v.setEditorId(userId);
        v.setEditorName(nickname(userId));
        v.setChangeSummary(summary == null || summary.isBlank() ? "第 " + newVersionNo + " 次保存" : summary);
        v.setChangeDetail(changeDetail);
        v.setRollbackFrom(rollbackFrom);
        tripVersionMapper.insert(v);

        trip.setVersionSeq(newVersionNo);
        trip.setCurrentVersionId(v.getId());
        tripMapper.updateById(trip);

        return toVO(v);
    }

    @Override
    public List<TripVersionVO> listVersions(Long tripId, Long userId) {
        Trip trip = tripMapper.selectById(tripId);
        if (trip == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        tripAccess.requireReadable(trip, userId);
        List<TripVersion> list = tripVersionMapper.selectList(new LambdaQueryWrapper<TripVersion>()
                .eq(TripVersion::getTripId, tripId)
                .orderByDesc(TripVersion::getVersionNo));
        List<TripVersionVO> result = new ArrayList<>();
        for (TripVersion v : list) {
            result.add(toVO(v));
        }
        return result;
    }

    @Override
    public TripVersionDetailVO versionDetail(Long tripId, Long userId, Integer versionNo) {
        Trip trip = tripMapper.selectById(tripId);
        if (trip == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        tripAccess.requireReadable(trip, userId);
        TripVersion v = requireVersion(tripId, versionNo);
        TripVersionDetailVO vo = new TripVersionDetailVO();
        copyBase(vo, v);
        vo.setSnapshot(v.getSnapshot());
        vo.setChangeDetail(v.getChangeDetail());
        return vo;
    }

    @Override
    public TripDiffVO diff(Long tripId, Long userId, Integer fromVersion, Integer toVersion) {
        Trip trip = tripMapper.selectById(tripId);
        if (trip == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        tripAccess.requireReadable(trip, userId);
        TripVersion from = requireVersion(tripId, fromVersion);
        TripVersion to = requireVersion(tripId, toVersion);
        return doDiff(from.getSnapshot(), to.getSnapshot(), fromVersion, toVersion);
    }

    @Override
    public void initFirstVersion(Trip trip, Long editorId, String editorName) {
        // 幂等：已有版本则跳过
        Long cnt = tripVersionMapper.selectCount(new LambdaQueryWrapper<TripVersion>()
                .eq(TripVersion::getTripId, trip.getId()));
        if (cnt != null && cnt > 0) {
            return;
        }
        TripVersion v = new TripVersion();
        v.setTripId(trip.getId());
        v.setVersionNo(1);
        v.setSnapshot(snapshotTrip(trip.getId()));
        v.setEditorId(editorId);
        v.setEditorName(editorName == null || editorName.isBlank() ? nickname(editorId) : editorName);
        v.setChangeSummary("初始行程");
        v.setChangeDetail(null);
        v.setRollbackFrom(null);
        tripVersionMapper.insert(v);

        trip.setVersionSeq(1);
        trip.setCurrentVersionId(v.getId());
        tripMapper.updateById(trip);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void restoreFromSnapshot(Long tripId, String snapshot) {
        // 清空当前天与地点项
        tripItemMapper.delete(new LambdaQueryWrapper<TripItem>().eq(TripItem::getTripId, tripId));
        tripDayMapper.delete(new LambdaQueryWrapper<TripDay>().eq(TripDay::getTripId, tripId));

        JsonNode root = parse(snapshot);
        if (root == null || !root.has("days") || !root.get("days").isArray()) {
            return;
        }
        for (JsonNode day : root.get("days")) {
            int dayIndex = day.has("dayIndex") ? day.get("dayIndex").asInt() : 0;
            TripDay d = new TripDay();
            d.setTripId(tripId);
            d.setDayIndex(dayIndex);
            d.setTitle(text(day, "title"));
            d.setRemark(text(day, "remark"));
            d.setSortOrder(dayIndex);
            tripDayMapper.insert(d);

            JsonNode items = day.get("items");
            if (items != null && items.isArray()) {
                int sort = 0;
                for (JsonNode it : items) {
                    TripItem item = new TripItem();
                    item.setTripId(tripId);
                    item.setDayId(d.getId());
                    item.setName(it.has("name") ? it.get("name").asText("") : "");
                    item.setItemType(it.has("itemType") ? it.get("itemType").asText("other") : "other");
                    if (it.hasNonNull("startTime")) {
                        item.setStartTime(LocalTime.parse(it.get("startTime").asText()));
                    }
                    if (it.hasNonNull("endTime")) {
                        item.setEndTime(LocalTime.parse(it.get("endTime").asText()));
                    }
                    if (it.hasNonNull("cost")) {
                        item.setCost(it.get("cost").asInt());
                    }
                    if (it.hasNonNull("remark")) {
                        item.setRemark(it.get("remark").asText());
                    }
                    if (it.hasNonNull("placeId")) {
                        item.setPlaceId(it.get("placeId").asLong());
                    }
                    item.setSource(item.getPlaceId() != null ? "library" : "custom");
                    item.setSortOrder(sort++);
                    tripItemMapper.insert(item);
                }
            }
        }
    }

    // ==================== 快照 ====================

    private String snapshotTrip(Long tripId) {
        List<TripDay> days = tripDayMapper.selectList(new LambdaQueryWrapper<TripDay>()
                .eq(TripDay::getTripId, tripId)
                .orderByAsc(TripDay::getDayIndex));
        ObjectNode root = objectMapper.createObjectNode();
        ArrayNode daysArr = root.putArray("days");
        for (TripDay day : days) {
            ObjectNode d = daysArr.addObject();
            d.put("dayIndex", day.getDayIndex());
            d.put("title", day.getTitle());
            d.put("remark", day.getRemark());
            ArrayNode itemsArr = d.putArray("items");
            List<TripItem> items = tripItemMapper.selectList(new LambdaQueryWrapper<TripItem>()
                    .eq(TripItem::getDayId, day.getId())
                    .orderByAsc(TripItem::getSortOrder)
                    .orderByAsc(TripItem::getId));
            for (TripItem item : items) {
                ObjectNode it = itemsArr.addObject();
                it.put("name", item.getName());
                it.put("itemType", item.getItemType());
                if (item.getStartTime() != null) {
                    it.put("startTime", item.getStartTime().toString());
                }
                if (item.getEndTime() != null) {
                    it.put("endTime", item.getEndTime().toString());
                }
                if (item.getCost() != null) {
                    it.put("cost", item.getCost());
                }
                if (item.getRemark() != null) {
                    it.put("remark", item.getRemark());
                }
                if (item.getPlaceId() != null) {
                    it.put("placeId", item.getPlaceId());
                }
            }
        }
        return root.toString();
    }

    // ==================== diff 引擎 ====================

    private TripDiffVO doDiff(String fromSnap, String toSnap, int fromVersion, int toVersion) {
        JsonNode from = parse(fromSnap);
        JsonNode to = parse(toSnap);
        TripDiffVO vo = new TripDiffVO();
        vo.setFromVersion(fromVersion);
        vo.setToVersion(toVersion);

        Map<Integer, JsonNode> fromDays = indexDays(from);
        Map<Integer, JsonNode> toDays = indexDays(to);
        TreeSet<Integer> all = new TreeSet<>(fromDays.keySet());
        all.addAll(toDays.keySet());

        List<TripDayDiff> dayDiffs = new ArrayList<>();
        for (int idx : all) {
            JsonNode fd = fromDays.get(idx);
            JsonNode td = toDays.get(idx);
            dayDiffs.add(diffDay(idx, fd, td));
        }
        vo.setDays(dayDiffs);
        return vo;
    }

    private TripDayDiff diffDay(int idx, JsonNode fd, JsonNode td) {
        TripDayDiff dd = new TripDayDiff();
        dd.setDayIndex(idx);
        if (fd == null) {
            dd.setStatus("added");
            dd.setTitleTo(text(td, "title"));
            dd.setRemarkTo(text(td, "remark"));
            dd.setFieldChanges(allFields(td, DAY_FIELDS, false));
            dd.setItems(diffItems(null, td));
        } else if (td == null) {
            dd.setStatus("removed");
            dd.setTitleFrom(text(fd, "title"));
            dd.setRemarkFrom(text(fd, "remark"));
            dd.setFieldChanges(allFields(fd, DAY_FIELDS, true));
            dd.setItems(diffItems(fd, null));
        } else {
            String t1 = text(fd, "title");
            String t2 = text(td, "title");
            String r1 = text(fd, "remark");
            String r2 = text(td, "remark");
            dd.setTitleFrom(t1);
            dd.setTitleTo(t2);
            dd.setRemarkFrom(r1);
            dd.setRemarkTo(r2);
            List<FieldChange> fc = new ArrayList<>();
            if (!Objects.equals(t1, t2)) {
                fc.add(fc("title", t1, t2));
            }
            if (!Objects.equals(r1, r2)) {
                fc.add(fc("remark", r1, r2));
            }
            dd.setFieldChanges(fc);
            List<TripItemDiff> items = diffItems(fd, td);
            dd.setItems(items);
            boolean dayChanged = !fc.isEmpty();
            boolean itemsChanged = items.stream().anyMatch(i -> !"unchanged".equals(i.getStatus()));
            dd.setStatus(dayChanged || itemsChanged ? "modified" : "unchanged");
        }
        return dd;
    }

    private List<TripItemDiff> diffItems(JsonNode fromDay, JsonNode toDay) {
        Map<String, JsonNode> fromItems = indexItems(fromDay);
        Map<String, JsonNode> toItems = indexItems(toDay);
        LinkedHashMap<String, JsonNode> merged = new LinkedHashMap<>(fromItems);
        for (Map.Entry<String, JsonNode> e : toItems.entrySet()) {
            merged.putIfAbsent(e.getKey(), e.getValue());
        }
        List<TripItemDiff> result = new ArrayList<>();
        for (Map.Entry<String, JsonNode> e : merged.entrySet()) {
            String name = e.getKey();
            JsonNode fi = fromItems.get(name);
            JsonNode ti = toItems.get(name);
            TripItemDiff id = new TripItemDiff();
            id.setName(name);
            if (fi == null) {
                id.setStatus("added");
                id.setFieldChanges(allFields(ti, ITEM_FIELDS, false));
            } else if (ti == null) {
                id.setStatus("removed");
                id.setFieldChanges(allFields(fi, ITEM_FIELDS, true));
            } else {
                List<FieldChange> fc = compareItem(fi, ti);
                id.setFieldChanges(fc);
                id.setStatus(fc.isEmpty() ? "unchanged" : "modified");
            }
            result.add(id);
        }
        return result;
    }

    private List<FieldChange> compareItem(JsonNode fi, JsonNode ti) {
        List<FieldChange> list = new ArrayList<>();
        for (String field : ITEM_FIELDS) {
            Object a = itemValue(fi, field);
            Object b = itemValue(ti, field);
            if (!Objects.equals(a, b)) {
                list.add(fc(field, a, b));
            }
        }
        return list;
    }

    /** added(removed=false)：from=null,to=值；removed(removed=true)：from=值,to=null。 */
    private List<FieldChange> allFields(JsonNode node, String[] fields, boolean removed) {
        List<FieldChange> list = new ArrayList<>();
        for (String f : fields) {
            Object v = itemValue(node, f);
            list.add(removed ? fc(f, v, null) : fc(f, null, v));
        }
        return list;
    }

    private Map<Integer, JsonNode> indexDays(JsonNode root) {
        Map<Integer, JsonNode> map = new LinkedHashMap<>();
        if (root == null || !root.has("days") || !root.get("days").isArray()) {
            return map;
        }
        for (JsonNode d : root.get("days")) {
            if (d.has("dayIndex")) {
                map.put(d.get("dayIndex").asInt(), d);
            }
        }
        return map;
    }

    private Map<String, JsonNode> indexItems(JsonNode day) {
        Map<String, JsonNode> map = new LinkedHashMap<>();
        if (day == null || !day.has("items") || !day.get("items").isArray()) {
            return map;
        }
        for (JsonNode it : day.get("items")) {
            String name = it.has("name") ? it.get("name").asText() : "";
            map.put(name, it);
        }
        return map;
    }

    private JsonNode parse(String snapshot) {
        if (snapshot == null || snapshot.isBlank()) {
            return objectMapper.createObjectNode();
        }
        try {
            return objectMapper.readTree(snapshot);
        } catch (Exception e) {
            return objectMapper.createObjectNode();
        }
    }

    private String text(JsonNode node, String field) {
        if (node == null) {
            return null;
        }
        JsonNode n = node.get(field);
        return n == null || n.isNull() ? null : n.asText();
    }

    private Object itemValue(JsonNode node, String field) {
        if (node == null) {
            return null;
        }
        JsonNode n = node.get(field);
        if (n == null || n.isNull()) {
            return null;
        }
        if (n.isNumber()) {
            return n.numberValue();
        }
        return n.asText();
    }

    private FieldChange fc(String field, Object from, Object to) {
        FieldChange c = new FieldChange();
        c.setField(field);
        c.setFrom(from);
        c.setTo(to);
        return c;
    }

    private String toJson(Object o) {
        try {
            return objectMapper.writeValueAsString(o);
        } catch (Exception e) {
            return null;
        }
    }

    private String nickname(Long userId) {
        User u = userMapper.selectById(userId);
        return u == null ? "用户" + userId : (u.getNickname() == null ? "用户" + userId : u.getNickname());
    }

    private TripVersion requireVersion(Long tripId, Integer versionNo) {
        TripVersion v = tripVersionMapper.selectOne(new LambdaQueryWrapper<TripVersion>()
                .eq(TripVersion::getTripId, tripId)
                .eq(TripVersion::getVersionNo, versionNo));
        if (v == null) {
            throw new BusinessException("版本不存在");
        }
        return v;
    }

    private TripVersionVO toVO(TripVersion v) {
        TripVersionVO vo = new TripVersionVO();
        copyBase(vo, v);
        return vo;
    }

    private void copyBase(TripVersionVO vo, TripVersion v) {
        vo.setId(v.getId());
        vo.setVersionNo(v.getVersionNo());
        vo.setEditorId(v.getEditorId());
        vo.setEditorName(v.getEditorName());
        vo.setChangeSummary(v.getChangeSummary());
        vo.setRollbackFrom(v.getRollbackFrom());
        vo.setCreatedAt(v.getCreatedAt());
    }
}
