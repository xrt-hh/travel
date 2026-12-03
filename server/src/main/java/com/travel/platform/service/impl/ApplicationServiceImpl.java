package com.travel.platform.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.travel.platform.common.BusinessException;
import com.travel.platform.common.ResultCode;
import com.travel.platform.dto.ApplyDTO;
import com.travel.platform.entity.Application;
import com.travel.platform.entity.Member;
import com.travel.platform.entity.Recruit;
import com.travel.platform.entity.User;
import com.travel.platform.entity.Waitlist;
import com.travel.platform.mapper.ApplicationMapper;
import com.travel.platform.mapper.MemberMapper;
import com.travel.platform.mapper.RecruitMapper;
import com.travel.platform.mapper.UserMapper;
import com.travel.platform.mapper.WaitlistMapper;
import com.travel.platform.service.ApplicationService;
import com.travel.platform.vo.ApplicationVO;
import com.travel.platform.vo.MemberVO;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 报名审批服务实现。
 * 名额控制核心：审批通过走事务 + SELECT...FOR UPDATE 悲观锁 recruit 行 + 唯一约束，
 * 正式成员数 < quota → 进正式成员；否则 → 进候补（member_role=backup + waitlist 队列）。
 */
@Service
public class ApplicationServiceImpl implements ApplicationService {

    private final ApplicationMapper applicationMapper;
    private final MemberMapper memberMapper;
    private final WaitlistMapper waitlistMapper;
    private final RecruitMapper recruitMapper;
    private final UserMapper userMapper;
    private final JdbcTemplate jdbcTemplate;

    public ApplicationServiceImpl(ApplicationMapper applicationMapper, MemberMapper memberMapper,
                                  WaitlistMapper waitlistMapper, RecruitMapper recruitMapper,
                                  UserMapper userMapper, JdbcTemplate jdbcTemplate) {
        this.applicationMapper = applicationMapper;
        this.memberMapper = memberMapper;
        this.waitlistMapper = waitlistMapper;
        this.recruitMapper = recruitMapper;
        this.userMapper = userMapper;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void apply(Long userId, Long recruitId, ApplyDTO dto) {
        Recruit recruit = recruitMapper.selectById(recruitId);
        if (recruit == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        if (!"recruiting".equals(recruit.getStatus())) {
            throw new BusinessException("该招募当前不可报名");
        }
        if (recruit.getOwnerId().equals(userId)) {
            throw new BusinessException("团主不能报名自己的招募");
        }
        Long cnt = applicationMapper.selectCount(new LambdaQueryWrapper<Application>()
                .eq(Application::getRecruitId, recruitId)
                .eq(Application::getUserId, userId));
        if (cnt != null && cnt > 0) {
            throw new BusinessException("已报名，请勿重复提交");
        }
        Application app = new Application();
        app.setRecruitId(recruitId);
        app.setUserId(userId);
        app.setReason(dto.getReason());
        app.setExtraPref(dto.getExtraPref());
        app.setStatus("pending");
        try {
            applicationMapper.insert(app);
        } catch (DuplicateKeyException e) {
            throw new BusinessException("已报名，请勿重复提交");
        }
    }

    @Override
    public List<ApplicationVO> applications(Long ownerId, Long recruitId) {
        requireOwner(ownerId, recruitId);
        List<Application> apps = applicationMapper.selectList(new LambdaQueryWrapper<Application>()
                .eq(Application::getRecruitId, recruitId)
                .orderByDesc(Application::getCreatedAt)
                .orderByDesc(Application::getId));
        if (apps.isEmpty()) {
            return List.of();
        }
        return toApplicationVOs(apps, null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void approve(Long ownerId, Long applicationId) {
        Application app = applicationMapper.selectById(applicationId);
        if (app == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        if (!"pending".equals(app.getStatus())) {
            throw new BusinessException("仅待审申请可审批");
        }
        requireOwner(ownerId, app.getRecruitId());

        // 悲观锁锁定 recruit 行，防并发超卖（名额判定与写入在同一事务内串行化）
        Recruit locked = recruitMapper.selectOne(new LambdaQueryWrapper<Recruit>()
                .eq(Recruit::getId, app.getRecruitId())
                .last("FOR UPDATE"));

        // 正式成员统计用当前读（FOR UPDATE），避免 RR 快照读看不到其他事务已提交的成员插入导致超卖
        long formalCount = memberMapper.selectCount(new LambdaQueryWrapper<Member>()
                .eq(Member::getRecruitId, app.getRecruitId())
                .ne(Member::getMemberRole, "backup")
                .isNull(Member::getLeftAt)
                .last("FOR UPDATE"));

        if (formalCount < locked.getQuota()) {
            insertMember(app.getRecruitId(), app.getUserId(), "member");
            app.setStatus("approved");
            // 名额满：recruiting → waiting（待成团）。由 TripFormedTask 定时任务在
            // 招募截止时间到后转 formed 并生成行程，避免满员瞬间即成团。
            if (formalCount + 1 >= locked.getQuota() && "recruiting".equals(locked.getStatus())) {
                locked.setStatus("waiting");
                recruitMapper.updateById(locked);
            }
        } else {
            insertMember(app.getRecruitId(), app.getUserId(), "backup");
            insertWaitlist(app.getRecruitId(), app.getUserId(), applicationId);
            app.setStatus("backup");
        }
        app.setDecidedAt(LocalDateTime.now());
        app.setDecidedBy(ownerId);
        applicationMapper.updateById(app);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void reject(Long ownerId, Long applicationId, String reason) {
        Application app = applicationMapper.selectById(applicationId);
        if (app == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        if (!"pending".equals(app.getStatus())) {
            throw new BusinessException("仅待审申请可审批");
        }
        requireOwner(ownerId, app.getRecruitId());
        app.setStatus("rejected");
        app.setRejectReason(reason);
        app.setDecidedAt(LocalDateTime.now());
        app.setDecidedBy(ownerId);
        applicationMapper.updateById(app);
    }

    @Override
    public Page<ApplicationVO> myApplications(Long userId, long pageNum, long pageSize) {
        pageNum = pageNum < 1 ? 1 : pageNum;
        pageSize = pageSize < 1 ? 20 : Math.min(pageSize, 100);
        Page<Application> page = applicationMapper.selectPage(new Page<>(pageNum, pageSize),
                new LambdaQueryWrapper<Application>()
                        .eq(Application::getUserId, userId)
                        .orderByDesc(Application::getCreatedAt)
                        .orderByDesc(Application::getId));
        Page<ApplicationVO> voPage = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        if (page.getRecords().isEmpty()) {
            voPage.setRecords(List.of());
            return voPage;
        }
        List<Application> apps = page.getRecords();
        // 招募标题批量回填
        List<Long> recruitIds = apps.stream().map(Application::getRecruitId).distinct().collect(Collectors.toList());
        Map<Long, String> titleMap = new HashMap<>();
        for (Recruit r : recruitMapper.selectBatchIds(recruitIds)) {
            titleMap.put(r.getId(), r.getTitle());
        }
        List<ApplicationVO> vos = toApplicationVOs(apps, titleMap);
        voPage.setRecords(vos);
        return voPage;
    }

    @Override
    public List<MemberVO> members(Long recruitId) {
        Recruit recruit = recruitMapper.selectById(recruitId);
        if (recruit == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        List<Member> members = memberMapper.selectList(new LambdaQueryWrapper<Member>()
                .eq(Member::getRecruitId, recruitId)
                .isNull(Member::getLeftAt));
        if (members.isEmpty()) {
            return List.of();
        }
        // 候补名次
        Map<Long, Integer> queueMap = new HashMap<>();
        List<Waitlist> wl = waitlistMapper.selectList(new LambdaQueryWrapper<Waitlist>()
                .eq(Waitlist::getRecruitId, recruitId));
        for (Waitlist w : wl) {
            queueMap.put(w.getUserId(), w.getQueueNo());
        }
        Map<Long, User> userMap = loadUsers(members.stream().map(Member::getUserId).collect(Collectors.toList()));
        // 团主 > 正式成员 > 候补（按名次）
        members.sort(Comparator
                .comparingInt((Member m) -> roleOrder(m.getMemberRole()))
                .thenComparing(m -> queueMap.getOrDefault(m.getUserId(), Integer.MAX_VALUE)));
        return members.stream().map(m -> {
            MemberVO vo = new MemberVO();
            vo.setId(m.getId());
            vo.setUserId(m.getUserId());
            vo.setMemberRole(m.getMemberRole());
            vo.setJoinedAt(m.getJoinedAt());
            User u = userMap.get(m.getUserId());
            if (u != null) {
                vo.setNickname(u.getNickname());
                vo.setAvatar(u.getAvatar());
                vo.setGender(u.getGender());
                vo.setAgeRange(u.getAgeRange());
                vo.setCity(u.getCity());
            }
            vo.setQueueNo(queueMap.get(m.getUserId()));
            return vo;
        }).collect(Collectors.toList());
    }

    /** 招募必须存在且属于团主，否则 404 / 403。 */
    private Recruit requireOwner(Long ownerId, Long recruitId) {
        Recruit recruit = recruitMapper.selectById(recruitId);
        if (recruit == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        if (!recruit.getOwnerId().equals(ownerId)) {
            throw new BusinessException(ResultCode.FORBIDDEN);
        }
        return recruit;
    }

    private void insertMember(Long recruitId, Long userId, String role) {
        Member m = new Member();
        m.setRecruitId(recruitId);
        m.setUserId(userId);
        m.setMemberRole(role);
        memberMapper.insert(m);
    }

    private void insertWaitlist(Long recruitId, Long userId, Long applicationId) {
        Waitlist w = new Waitlist();
        w.setRecruitId(recruitId);
        w.setUserId(userId);
        w.setApplicationId(applicationId);
        w.setQueueNo(nextQueueNo(recruitId));
        w.setStatus("waiting");
        waitlistMapper.insert(w);
    }

    private int nextQueueNo(Long recruitId) {
        Integer max = jdbcTemplate.queryForObject(
                "SELECT COALESCE(MAX(queue_no), 0) FROM waitlist WHERE recruit_id = ?",
                Integer.class, recruitId);
        return (max == null ? 0 : max) + 1;
    }

    /** 申请列表 VO 填充：资料卡 + 候补名次（titleMap 用于我的申请回填招募标题）。 */
    private List<ApplicationVO> toApplicationVOs(List<Application> apps, Map<Long, String> titleMap) {
        List<Long> userIds = apps.stream().map(Application::getUserId).distinct().collect(Collectors.toList());
        Map<Long, User> userMap = loadUsers(userIds);
        // 候补名次 by application_id
        List<Long> appIds = apps.stream().map(Application::getId).collect(Collectors.toList());
        Map<Long, Integer> queueMap = new HashMap<>();
        if (!appIds.isEmpty()) {
            List<Waitlist> wl = waitlistMapper.selectList(new LambdaQueryWrapper<Waitlist>()
                    .in(Waitlist::getApplicationId, appIds));
            for (Waitlist w : wl) {
                queueMap.put(w.getApplicationId(), w.getQueueNo());
            }
        }
        List<ApplicationVO> vos = new ArrayList<>();
        for (Application app : apps) {
            ApplicationVO vo = new ApplicationVO();
            vo.setId(app.getId());
            vo.setRecruitId(app.getRecruitId());
            vo.setUserId(app.getUserId());
            vo.setReason(app.getReason());
            vo.setExtraPref(app.getExtraPref());
            vo.setStatus(app.getStatus());
            vo.setCreatedAt(app.getCreatedAt());
            vo.setDecidedAt(app.getDecidedAt());
            vo.setRejectReason(app.getRejectReason());
            if (titleMap != null) {
                vo.setRecruitTitle(titleMap.get(app.getRecruitId()));
            }
            User u = userMap.get(app.getUserId());
            if (u != null) {
                vo.setNickname(u.getNickname());
                vo.setAvatar(u.getAvatar());
                vo.setGender(u.getGender());
                vo.setAgeRange(u.getAgeRange());
                vo.setCity(u.getCity());
            }
            vo.setQueueNo(queueMap.get(app.getId()));
            vos.add(vo);
        }
        return vos;
    }

    private Map<Long, User> loadUsers(List<Long> userIds) {
        Map<Long, User> map = new HashMap<>();
        if (userIds.isEmpty()) {
            return map;
        }
        for (User u : userMapper.selectBatchIds(userIds)) {
            map.put(u.getId(), u);
        }
        return map;
    }

    private int roleOrder(String role) {
        if ("owner".equals(role)) {
            return 0;
        }
        if ("member".equals(role)) {
            return 1;
        }
        return 2; // backup
    }
}
