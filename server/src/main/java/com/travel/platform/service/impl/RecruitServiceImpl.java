package com.travel.platform.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.travel.platform.common.BusinessException;
import com.travel.platform.common.ResultCode;
import com.travel.platform.dto.RecruitCreateDTO;
import com.travel.platform.dto.RecruitListDTO;
import com.travel.platform.entity.Favorite;
import com.travel.platform.entity.Place;
import com.travel.platform.entity.Recruit;
import com.travel.platform.entity.RecruitTag;
import com.travel.platform.entity.Tag;
import com.travel.platform.mapper.FavoriteMapper;
import com.travel.platform.mapper.PlaceMapper;
import com.travel.platform.mapper.RecruitMapper;
import com.travel.platform.mapper.RecruitTagMapper;
import com.travel.platform.mapper.TagMapper;
import com.travel.platform.service.RecruitService;
import com.travel.platform.vo.RecruitListVO;
import com.travel.platform.vo.RecruitVO;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 招募服务实现。
 */
@Service
public class RecruitServiceImpl implements RecruitService {

    private static final int DEFAULT_BACKUP_HOURS = 24;
    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 100;

    private final RecruitMapper recruitMapper;
    private final PlaceMapper placeMapper;
    private final TagMapper tagMapper;
    private final RecruitTagMapper recruitTagMapper;
    private final FavoriteMapper favoriteMapper;
    private final JdbcTemplate jdbcTemplate;

    public RecruitServiceImpl(RecruitMapper recruitMapper, PlaceMapper placeMapper,
                              TagMapper tagMapper, RecruitTagMapper recruitTagMapper,
                              FavoriteMapper favoriteMapper, JdbcTemplate jdbcTemplate) {
        this.recruitMapper = recruitMapper;
        this.placeMapper = placeMapper;
        this.tagMapper = tagMapper;
        this.recruitTagMapper = recruitTagMapper;
        this.favoriteMapper = favoriteMapper;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RecruitVO create(Long ownerId, RecruitCreateDTO dto) {
        validate(dto);
        boolean explore = "explore".equals(dto.getRecruitType());
        if (explore) {
            checkTitleNoPlace(dto.getTitle());
        }

        Recruit recruit = new Recruit();
        recruit.setOwnerId(ownerId);
        recruit.setRecruitType(dto.getRecruitType());
        recruit.setTitle(dto.getTitle());
        recruit.setDescription(dto.getDescription());
        recruit.setCoverUrl(dto.getCoverUrl());
        recruit.setDestinationId(dto.getDestinationId());
        recruit.setDestinationVisible(explore ? 0 : 1);
        recruit.setDraftItinerary(dto.getDraftItinerary());
        recruit.setDraftVisible(explore ? 0 : 1);
        recruit.setBudgetMin(dto.getBudgetMin());
        recruit.setBudgetMax(dto.getBudgetMax());
        recruit.setBudgetDesc(dto.getBudgetDesc());
        recruit.setDays(dto.getDays());
        recruit.setStartDate(dto.getStartDate());
        recruit.setEndDate(dto.getEndDate());
        recruit.setRecruitDeadline(dto.getRecruitDeadline());
        recruit.setQuota(dto.getQuota());
        recruit.setBackupConfirmHours(
                dto.getBackupConfirmHours() == null ? DEFAULT_BACKUP_HOURS : dto.getBackupConfirmHours());
        recruit.setGenderReq(dto.getGenderReq());
        recruit.setAgeReq(dto.getAgeReq());
        recruit.setFitnessReq(dto.getFitnessReq());
        recruit.setStatus(Boolean.TRUE.equals(dto.getSubmitNow()) ? "pending" : "draft");
        recruit.setRevealed(0);
        recruit.setViewCount(0);
        recruitMapper.insert(recruit);
        bindTags(recruit.getId(), dto.getTagIds());

        return toVO(recruit);
    }

    @Override
    public Page<RecruitListVO> list(RecruitListDTO dto) {
        long pageNum = (dto.getPageNum() == null || dto.getPageNum() < 1) ? 1 : dto.getPageNum();
        long pageSize = (dto.getPageSize() == null || dto.getPageSize() < 1) ? DEFAULT_PAGE_SIZE : dto.getPageSize();
        pageSize = Math.min(pageSize, MAX_PAGE_SIZE);

        LambdaQueryWrapper<Recruit> wrapper = new LambdaQueryWrapper<>();
        // 列表只展示「招募中」，draft/pending 不公开，cancelled/finished/failed 不展示
        wrapper.eq(Recruit::getStatus, "recruiting");

        // 维度2：招募类型
        wrapper.eq(StringUtils.hasText(dto.getRecruitType()), Recruit::getRecruitType, dto.getRecruitType());
        // 维度3：出发日期区间
        wrapper.ge(dto.getStartDateFrom() != null, Recruit::getStartDate, dto.getStartDateFrom());
        wrapper.le(dto.getStartDateTo() != null, Recruit::getStartDate, dto.getStartDateTo());
        // 维度4：天数区间
        wrapper.ge(dto.getDaysMin() != null, Recruit::getDays, dto.getDaysMin());
        wrapper.le(dto.getDaysMax() != null, Recruit::getDays, dto.getDaysMax());
        // 维度5：预算区间（交集语义：招募预算区间与用户筛选区间有重叠即命中）
        wrapper.ge(dto.getBudgetMin() != null, Recruit::getBudgetMax, dto.getBudgetMin());
        wrapper.le(dto.getBudgetMax() != null, Recruit::getBudgetMin, dto.getBudgetMax());

        // 维度1：主题标签（多选 OR）
        if (dto.getTagIds() != null && !dto.getTagIds().isEmpty()) {
            List<Long> ids = recruitIdsByTagIds(dto.getTagIds());
            wrapper.in(Recruit::getId, ids.isEmpty() ? List.of(-1L) : ids);
        }

        // 搜索：标题 + 描述 + 标签名（不搜目的地）
        if (StringUtils.hasText(dto.getKeyword())) {
            String kw = dto.getKeyword();
            List<Long> tagMatched = recruitIdsByTagKeyword(kw);
            wrapper.and(w -> w.like(Recruit::getTitle, kw)
                    .or().like(Recruit::getDescription, kw)
                    .or().in(!tagMatched.isEmpty(), Recruit::getId, tagMatched));
        }

        // 维度6：名额状态（正式成员数 vs quota）
        if ("available".equals(dto.getQuotaStatus())) {
            wrapper.apply("recruit.quota > (SELECT COUNT(*) FROM `member` m "
                    + "WHERE m.recruit_id = recruit.id AND m.member_role <> 'backup' AND m.left_at IS NULL)");
        } else if ("full".equals(dto.getQuotaStatus())) {
            wrapper.apply("recruit.quota <= (SELECT COUNT(*) FROM `member` m "
                    + "WHERE m.recruit_id = recruit.id AND m.member_role <> 'backup' AND m.left_at IS NULL)");
        }

        // 排序：latest（默认，最新发布）/ soonest（即将出发）/ hottest（最热门=报名人数）
        String sort = dto.getSort() == null ? "latest" : dto.getSort();
        if ("soonest".equals(sort)) {
            wrapper.orderByAsc(Recruit::getStartDate).orderByDesc(Recruit::getId);
        } else if ("hottest".equals(sort)) {
            wrapper.last("ORDER BY (SELECT COUNT(*) FROM `member` m "
                    + "WHERE m.recruit_id = recruit.id AND m.left_at IS NULL) DESC, "
                    + "recruit.created_at DESC, recruit.id DESC");
        } else {
            wrapper.orderByDesc(Recruit::getCreatedAt).orderByDesc(Recruit::getId);
        }

        Page<Recruit> page = recruitMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        List<Recruit> records = page.getRecords();

        Page<RecruitListVO> voPage = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        if (records.isEmpty()) {
            voPage.setRecords(List.of());
            return voPage;
        }

        List<Long> ids = records.stream().map(Recruit::getId).collect(Collectors.toList());
        Map<Long, List<String>> tagNames = loadTagNames(ids);
        Map<Long, long[]> memberStats = loadMemberStats(ids);

        List<RecruitListVO> voList = records.stream()
                .map(r -> toListVO(r, tagNames, memberStats, true))
                .collect(Collectors.toList());
        voPage.setRecords(voList);
        return voPage;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RecruitVO getDetail(Long id, Long currentUserId) {
        Recruit recruit = recruitMapper.selectById(id);
        if (recruit == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        int newCount = (recruit.getViewCount() == null ? 0 : recruit.getViewCount()) + 1;
        // 浏览量原子 +1，避免并发「读-改-写」丢失更新
        recruitMapper.update(null, new LambdaUpdateWrapper<Recruit>()
                .eq(Recruit::getId, id)
                .setSql("view_count = view_count + 1"));
        recruit.setViewCount(newCount);
        RecruitVO vo = desensitize(recruit);
        // 详情页名额状态：正式成员数 + 报名人数
        Map<Long, long[]> stats = loadMemberStats(List.of(id));
        long[] s = stats.get(id);
        vo.setMemberCount(s == null ? 0 : (int) s[0]);
        vo.setApplicantCount(s == null ? 0 : (int) s[1]);
        // 登录态回填收藏状态（游客 currentUserId 为 null → favorited 保持 null）
        if (currentUserId != null) {
            Long cnt = favoriteMapper.selectCount(new LambdaQueryWrapper<Favorite>()
                    .eq(Favorite::getUserId, currentUserId)
                    .eq(Favorite::getRecruitId, id));
            vo.setFavorited(cnt != null && cnt > 0);
        }
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void favorite(Long userId, Long recruitId) {
        Recruit recruit = recruitMapper.selectById(recruitId);
        if (recruit == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        try {
            Favorite f = new Favorite();
            f.setUserId(userId);
            f.setRecruitId(recruitId);
            favoriteMapper.insert(f);
        } catch (DuplicateKeyException e) {
            // 幂等：已收藏则忽略，唯一约束兜底
        }
    }

    @Override
    public void unfavorite(Long userId, Long recruitId) {
        favoriteMapper.delete(new LambdaQueryWrapper<Favorite>()
                .eq(Favorite::getUserId, userId)
                .eq(Favorite::getRecruitId, recruitId));
    }

    @Override
    public Page<RecruitListVO> favorites(Long userId, long pageNum, long pageSize) {
        pageNum = pageNum < 1 ? 1 : pageNum;
        pageSize = pageSize < 1 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);

        Page<Favorite> favPage = favoriteMapper.selectPage(new Page<>(pageNum, pageSize),
                new LambdaQueryWrapper<Favorite>()
                        .eq(Favorite::getUserId, userId)
                        .orderByDesc(Favorite::getCreatedAt)
                        .orderByDesc(Favorite::getId));
        Page<RecruitListVO> voPage = new Page<>(favPage.getCurrent(), favPage.getSize(), favPage.getTotal());
        List<Favorite> favs = favPage.getRecords();
        if (favs.isEmpty()) {
            voPage.setRecords(List.of());
            return voPage;
        }

        List<Long> recruitIds = favs.stream().map(Favorite::getRecruitId).collect(Collectors.toList());
        // 已逻辑删除的招募会被 @TableLogic 过滤，自然不返回
        Map<Long, Recruit> recruitMap = recruitMapper.selectBatchIds(recruitIds).stream()
                .collect(Collectors.toMap(Recruit::getId, r -> r));
        Map<Long, List<String>> tagNames = loadTagNames(recruitIds);
        Map<Long, long[]> memberStats = loadMemberStats(recruitIds);

        List<RecruitListVO> list = new ArrayList<>();
        for (Long rid : recruitIds) {
            Recruit r = recruitMap.get(rid);
            if (r == null) {
                continue;
            }
            list.add(toListVO(r, tagNames, memberStats, true));
        }
        voPage.setRecords(list);
        return voPage;
    }

    @Override
    public Page<RecruitListVO> mine(Long ownerId, long pageNum, long pageSize) {
        pageNum = pageNum < 1 ? 1 : pageNum;
        pageSize = pageSize < 1 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);

        Page<Recruit> page = recruitMapper.selectPage(new Page<>(pageNum, pageSize),
                new LambdaQueryWrapper<Recruit>()
                        .eq(Recruit::getOwnerId, ownerId)
                        .orderByDesc(Recruit::getCreatedAt)
                        .orderByDesc(Recruit::getId));
        Page<RecruitListVO> voPage = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        List<Recruit> records = page.getRecords();
        if (records.isEmpty()) {
            voPage.setRecords(List.of());
            return voPage;
        }
        List<Long> ids = records.stream().map(Recruit::getId).collect(Collectors.toList());
        Map<Long, List<String>> tagNames = loadTagNames(ids);
        Map<Long, long[]> memberStats = loadMemberStats(ids);
        // 团主看自己的招募不脱敏（探索式目的地/封面是团主自己设的，无需藏）
        List<RecruitListVO> voList = records.stream()
                .map(r -> toListVO(r, tagNames, memberStats, false))
                .collect(Collectors.toList());
        voPage.setRecords(voList);
        return voPage;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RecruitVO submit(Long operatorId, Long id) {
        Recruit recruit = requireOwned(operatorId, id);
        if (!"draft".equals(recruit.getStatus())) {
            throw new BusinessException("仅草稿状态可提交审核");
        }
        if (recruit.getRecruitDeadline() != null
                && recruit.getRecruitDeadline().isBefore(LocalDateTime.now())) {
            throw new BusinessException("招募已截止，无法提交审核");
        }
        recruitMapper.update(null, new LambdaUpdateWrapper<Recruit>()
                .eq(Recruit::getId, id)
                .set(Recruit::getStatus, "pending"));
        recruit.setStatus("pending");
        return toVO(recruit);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RecruitVO cancel(Long operatorId, Long id) {
        Recruit recruit = requireOwned(operatorId, id);
        String status = recruit.getStatus();
        if ("draft".equals(status)) {
            throw new BusinessException("草稿状态请直接删除，无需取消");
        }
        if (!"pending".equals(status) && !"recruiting".equals(status)) {
            throw new BusinessException("当前状态不可取消");
        }
        recruitMapper.update(null, new LambdaUpdateWrapper<Recruit>()
                .eq(Recruit::getId, id)
                .set(Recruit::getStatus, "cancelled"));
        recruit.setStatus("cancelled");
        return toVO(recruit);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteDraft(Long operatorId, Long id) {
        Recruit recruit = requireOwned(operatorId, id);
        if (!"draft".equals(recruit.getStatus())) {
            throw new BusinessException("仅草稿状态可删除");
        }
        // @TableLogic 软删：deleteById 将 deleted 置 1，而非物理删除
        recruitMapper.deleteById(id);
    }

    /**
     * 校验招募存在且属于当前操作者，否则抛 404 / 403；通过则返回实体。
     */
    private Recruit requireOwned(Long operatorId, Long id) {
        Recruit recruit = recruitMapper.selectById(id);
        if (recruit == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        if (!recruit.getOwnerId().equals(operatorId)) {
            throw new BusinessException(ResultCode.FORBIDDEN);
        }
        return recruit;
    }

    /**
     * 探索式脱敏：未揭晓时目的地、行程草案、封面三处不可见。
     * 在服务端数据层置 null（而非前端隐藏），保证 Postman 直调接口同样不泄露。
     * 预算字段保留（探索式「只公开预算」）。权限粒度：对外读接口一律脱敏，不看角色。
     */
    private RecruitVO desensitize(Recruit r) {
        RecruitVO vo = toVO(r);
        if ("explore".equals(r.getRecruitType()) && r.getRevealed() != null && r.getRevealed() == 0) {
            vo.setDestinationId(null);
            vo.setDestinationName(null);
            vo.setDraftItinerary(null);
            vo.setCoverUrl(null);
        }
        return vo;
    }

    /**
     * 绑定主题标签：发布时把 tagIds 写入 recruit_tag 关联表。
     * tagIds 可空；去重后逐个校验标签存在且启用，再落库。
     */
    private void bindTags(Long recruitId, List<Long> tagIds) {
        if (tagIds == null || tagIds.isEmpty()) {
            return;
        }
        Set<Long> distinct = new LinkedHashSet<>(tagIds);
        for (Long tagId : distinct) {
            if (tagId == null) {
                continue;
            }
            Tag tag = tagMapper.selectById(tagId);
            if (tag == null || tag.getStatus() == null || tag.getStatus() != 1) {
                throw new BusinessException("标签不存在或已停用");
            }
            RecruitTag rt = new RecruitTag();
            rt.setRecruitId(recruitId);
            rt.setTagId(tagId);
            recruitTagMapper.insert(rt);
        }
    }

    /** 按标签 id 集查出关联的招募 id（去重），用于标签筛选与标签名搜索。 */
    private List<Long> recruitIdsByTagIds(List<Long> tagIds) {
        LambdaQueryWrapper<RecruitTag> w = new LambdaQueryWrapper<>();
        w.in(RecruitTag::getTagId, tagIds).select(RecruitTag::getRecruitId);
        return recruitTagMapper.selectList(w).stream()
                .map(RecruitTag::getRecruitId)
                .distinct()
                .collect(Collectors.toList());
    }

    /** 按关键字模糊匹配标签名，返回命中的招募 id 集合。 */
    private List<Long> recruitIdsByTagKeyword(String kw) {
        LambdaQueryWrapper<Tag> w = new LambdaQueryWrapper<>();
        w.like(Tag::getName, kw).select(Tag::getId);
        List<Long> tagIds = tagMapper.selectList(w).stream().map(Tag::getId).collect(Collectors.toList());
        if (tagIds.isEmpty()) {
            return List.of();
        }
        return recruitIdsByTagIds(tagIds);
    }

    /** 批量回填标签名（按 sort_order 升序），返回 recruitId -> 标签名列表。 */
    private Map<Long, List<String>> loadTagNames(List<Long> ids) {
        String sql = "SELECT rt.recruit_id AS recruit_id, t.name AS name "
                + "FROM recruit_tag rt JOIN tag t ON rt.tag_id = t.id "
                + "WHERE rt.recruit_id IN (" + placeholders(ids) + ") "
                + "ORDER BY rt.recruit_id, t.sort_order, t.id";
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql, ids.toArray());
        Map<Long, List<String>> map = new HashMap<>();
        for (Map<String, Object> row : rows) {
            long rid = ((Number) row.get("recruit_id")).longValue();
            map.computeIfAbsent(rid, k -> new ArrayList<>()).add((String) row.get("name"));
        }
        return map;
    }

    /** 批量统计成员数：member_cnt=正式成员（非 backup），applicant_cnt=正式+候补（均未退出）。 */
    private Map<Long, long[]> loadMemberStats(List<Long> ids) {
        String sql = "SELECT recruit_id, "
                + "SUM(CASE WHEN member_role <> 'backup' THEN 1 ELSE 0 END) AS member_cnt, "
                + "COUNT(*) AS applicant_cnt "
                + "FROM `member` WHERE recruit_id IN (" + placeholders(ids) + ") AND left_at IS NULL "
                + "GROUP BY recruit_id";
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql, ids.toArray());
        Map<Long, long[]> map = new HashMap<>();
        for (Map<String, Object> row : rows) {
            long rid = ((Number) row.get("recruit_id")).longValue();
            long mc = row.get("member_cnt") == null ? 0 : ((Number) row.get("member_cnt")).longValue();
            long ac = row.get("applicant_cnt") == null ? 0 : ((Number) row.get("applicant_cnt")).longValue();
            map.put(rid, new long[]{mc, ac});
        }
        return map;
    }

    /** 生成 IN 子句占位符，如 "?,?,?"。 */
    private String placeholders(List<Long> ids) {
        return ids.stream().map(i -> "?").collect(Collectors.joining(","));
    }

    private RecruitListVO toListVO(Recruit r, Map<Long, List<String>> tagNames, Map<Long, long[]> memberStats,
                                   boolean desensitize) {
        RecruitListVO vo = new RecruitListVO();
        vo.setId(r.getId());
        vo.setOwnerId(r.getOwnerId());
        vo.setRecruitType(r.getRecruitType());
        vo.setTitle(r.getTitle());
        vo.setDescription(r.getDescription());
        vo.setCoverUrl(r.getCoverUrl());
        vo.setDestinationId(r.getDestinationId());
        vo.setDestinationVisible(r.getDestinationVisible());
        vo.setBudgetMin(r.getBudgetMin());
        vo.setBudgetMax(r.getBudgetMax());
        vo.setBudgetDesc(r.getBudgetDesc());
        vo.setDays(r.getDays());
        vo.setStartDate(r.getStartDate());
        vo.setEndDate(r.getEndDate());
        vo.setQuota(r.getQuota());
        vo.setStatus(r.getStatus());
        vo.setViewCount(r.getViewCount());
        vo.setCreatedAt(r.getCreatedAt());
        vo.setRejectReason(r.getRejectReason());

        // 探索式未揭晓：目的地、封面不可见（列表卡片不返回行程草案）。
        // 团主「我发布的」desensitize=false 不脱敏（目的地/封面是团主自己设的，无需藏）。
        if (desensitize && "explore".equals(r.getRecruitType()) && r.getRevealed() != null && r.getRevealed() == 0) {
            vo.setDestinationId(null);
            vo.setCoverUrl(null);
        }
        vo.setTagNames(tagNames.getOrDefault(r.getId(), List.of()));
        long[] s = memberStats.get(r.getId());
        vo.setMemberCount(s == null ? 0 : (int) s[0]);
        vo.setApplicantCount(s == null ? 0 : (int) s[1]);
        return vo;
    }

    /** 字段校验：对齐 schema 的 CHECK 约束，避免 DB 层报错且给出友好提示。 */
    private void validate(RecruitCreateDTO dto) {
        if (dto.getEndDate().isBefore(dto.getStartDate())) {
            throw new BusinessException("结束日期不能早于出发日期");
        }
        // schema CHECK：recruit_deadline <= start_date（date 按当日 00:00:00 比较）
        if (dto.getRecruitDeadline().isAfter(dto.getStartDate().atStartOfDay())) {
            throw new BusinessException("招募截止时间必须早于出发日期");
        }
        if (dto.getBudgetMin() != null && dto.getBudgetMax() != null
                && dto.getBudgetMax() < dto.getBudgetMin()) {
            throw new BusinessException("预算上限不能低于预算下限");
        }
        if (dto.getDays() != null && dto.getDays() <= 0) {
            throw new BusinessException("天数必须大于 0");
        }
        if (dto.getBackupConfirmHours() != null
                && (dto.getBackupConfirmHours() < 6 || dto.getBackupConfirmHours() > 72)) {
            throw new BusinessException("递补确认时限需在 6-72 小时之间");
        }
    }

    /** 探索式标题不得含地名：用 place 表的名称与城市做包含匹配。 */
    private void checkTitleNoPlace(String title) {
        List<Place> places = placeMapper.selectList(null);
        for (Place p : places) {
            if (StringUtils.hasText(p.getName()) && title.contains(p.getName())) {
                throw new BusinessException("探索式标题不得含地名");
            }
            if (StringUtils.hasText(p.getCity()) && title.contains(p.getCity())) {
                throw new BusinessException("探索式标题不得含地名");
            }
        }
    }

    private RecruitVO toVO(Recruit r) {
        RecruitVO vo = new RecruitVO();
        vo.setId(r.getId());
        vo.setOwnerId(r.getOwnerId());
        vo.setRecruitType(r.getRecruitType());
        vo.setTitle(r.getTitle());
        vo.setDescription(r.getDescription());
        vo.setCoverUrl(r.getCoverUrl());
        vo.setDestinationId(r.getDestinationId());
        vo.setDestinationVisible(r.getDestinationVisible());
        vo.setDraftItinerary(r.getDraftItinerary());
        vo.setDraftVisible(r.getDraftVisible());
        vo.setBudgetMin(r.getBudgetMin());
        vo.setBudgetMax(r.getBudgetMax());
        vo.setBudgetDesc(r.getBudgetDesc());
        vo.setDays(r.getDays());
        vo.setStartDate(r.getStartDate());
        vo.setEndDate(r.getEndDate());
        vo.setRecruitDeadline(r.getRecruitDeadline());
        vo.setQuota(r.getQuota());
        vo.setBackupConfirmHours(r.getBackupConfirmHours());
        vo.setStatus(r.getStatus());
        vo.setGenderReq(r.getGenderReq());
        vo.setAgeReq(r.getAgeReq());
        vo.setFitnessReq(r.getFitnessReq());
        vo.setRevealed(r.getRevealed());
        vo.setViewCount(r.getViewCount());
        vo.setRejectReason(r.getRejectReason());

        // 详情页补字段：标签名 + 目的地名称（null 安全）
        vo.setTagNames(loadTagNames(List.of(r.getId())).getOrDefault(r.getId(), List.of()));
        if (r.getDestinationId() != null) {
            Place place = placeMapper.selectById(r.getDestinationId());
            vo.setDestinationName(place == null ? null : place.getName());
        }
        return vo;
    }
}
