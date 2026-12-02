package com.travel.platform.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.travel.platform.common.BusinessException;
import com.travel.platform.common.ResultCode;
import com.travel.platform.dto.LoginDTO;
import com.travel.platform.entity.Recruit;
import com.travel.platform.entity.User;
import com.travel.platform.mapper.RecruitMapper;
import com.travel.platform.mapper.UserMapper;
import com.travel.platform.service.AdminService;
import com.travel.platform.util.JwtUtil;
import com.travel.platform.vo.LoginVO;
import com.travel.platform.vo.RecruitAuditVO;
import com.travel.platform.vo.UserVO;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 管理员服务实现。登录复用 user 表（role=admin 即管理员，无独立 admin 表）。
 * 招募审核只审形式项：字段空 / 敏感词 / 封面合规。
 */
@Service
public class AdminServiceImpl implements AdminService {

    /** 本地敏感词库（演示用，简单命中即提示，不做内容质量主观审核）。 */
    private static final Set<String> SENSITIVE_WORDS = Set.of(
            "诈骗", "赌博", "色情", "传销", "暴力", "代购", "贷款", "刷单");

    private final UserMapper userMapper;
    private final RecruitMapper recruitMapper;
    private final JwtUtil jwtUtil;
    private final BCryptPasswordEncoder passwordEncoder;

    public AdminServiceImpl(UserMapper userMapper, RecruitMapper recruitMapper,
                            JwtUtil jwtUtil, BCryptPasswordEncoder passwordEncoder) {
        this.userMapper = userMapper;
        this.recruitMapper = recruitMapper;
        this.jwtUtil = jwtUtil;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public LoginVO login(LoginDTO dto) {
        User user = userMapper.selectOne(
                Wrappers.<User>lambdaQuery().eq(User::getPhone, dto.getPhone()));
        if (user == null || !passwordEncoder.matches(dto.getPassword(), user.getPassword())) {
            throw new BusinessException("账号或密码错误");
        }
        if (!"admin".equals(user.getRole())) {
            throw new BusinessException(ResultCode.FORBIDDEN.getCode(), "非管理员账号，无权登录后台");
        }
        if (user.getStatus() != null && user.getStatus() == 0) {
            throw new BusinessException(ResultCode.FORBIDDEN.getCode(), "账号已被禁用");
        }
        LoginVO vo = new LoginVO();
        vo.setToken(jwtUtil.generateToken(user.getId(), user.getRole()));
        vo.setUser(toVO(user));
        return vo;
    }

    @Override
    public List<RecruitAuditVO> pendingList() {
        List<Recruit> list = recruitMapper.selectList(new LambdaQueryWrapper<Recruit>()
                .eq(Recruit::getStatus, "pending")
                .orderByDesc(Recruit::getCreatedAt)
                .orderByDesc(Recruit::getId));
        return list.stream().map(this::toAuditVO).collect(Collectors.toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void approve(Long recruitId) {
        requirePending(recruitId);
        recruitMapper.update(null, new LambdaUpdateWrapper<Recruit>()
                .eq(Recruit::getId, recruitId)
                .set(Recruit::getStatus, "recruiting")
                .set(Recruit::getRejectReason, null));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void reject(Long recruitId, String reason) {
        requirePending(recruitId);
        recruitMapper.update(null, new LambdaUpdateWrapper<Recruit>()
                .eq(Recruit::getId, recruitId)
                .set(Recruit::getStatus, "draft")
                .set(Recruit::getRejectReason, reason));
    }

    /** 校验招募存在且为待审核状态，否则抛 404 / 400。 */
    private Recruit requirePending(Long id) {
        Recruit r = recruitMapper.selectById(id);
        if (r == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        if (!"pending".equals(r.getStatus())) {
            throw new BusinessException("仅待审核状态可执行审核");
        }
        return r;
    }

    /** 自动体检：形式项（字段空 / 敏感词 / 封面合规）检查，返回问题清单。 */
    private RecruitAuditVO toAuditVO(Recruit r) {
        RecruitAuditVO vo = new RecruitAuditVO();
        vo.setId(r.getId());
        vo.setOwnerId(r.getOwnerId());
        vo.setRecruitType(r.getRecruitType());
        vo.setTitle(r.getTitle());
        vo.setDescription(r.getDescription());
        vo.setCoverUrl(r.getCoverUrl());
        vo.setStatus(r.getStatus());
        vo.setStartDate(r.getStartDate());
        vo.setEndDate(r.getEndDate());
        vo.setCreatedAt(r.getCreatedAt());

        List<String> issues = new ArrayList<>();
        if (!StringUtils.hasText(r.getTitle())) {
            issues.add("标题为空");
        }
        if (!StringUtils.hasText(r.getDescription())) {
            issues.add("描述为空");
        }
        if (r.getDays() == null || r.getDays() <= 0) {
            issues.add("天数缺失");
        }
        if (r.getStartDate() == null || r.getEndDate() == null) {
            issues.add("出发/结束日期缺失");
        }
        if (r.getRecruitDeadline() == null) {
            issues.add("招募截止时间缺失");
        }
        if (r.getQuota() == null || r.getQuota() <= 0) {
            issues.add("名额缺失");
        }
        String text = (r.getTitle() == null ? "" : r.getTitle())
                + " " + (r.getDescription() == null ? "" : r.getDescription());
        for (String word : SENSITIVE_WORDS) {
            if (text.contains(word)) {
                issues.add("文案命中敏感词：" + word);
                break;
            }
        }
        // 封面合规仅对普通招募生效（探索式封面揭晓前不公开，管理员不可见）
        if ("normal".equals(r.getRecruitType()) && !StringUtils.hasText(r.getCoverUrl())) {
            issues.add("封面图缺失");
        }
        vo.setIssues(issues);
        return vo;
    }

    private UserVO toVO(User user) {
        UserVO vo = new UserVO();
        vo.setId(user.getId());
        vo.setPhone(user.getPhone());
        vo.setNickname(user.getNickname());
        vo.setAvatar(user.getAvatar());
        vo.setGender(user.getGender());
        vo.setAgeRange(user.getAgeRange());
        vo.setCity(user.getCity());
        vo.setInterestTags(user.getInterestTags());
        return vo;
    }
}
