package com.travel.platform.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.travel.platform.common.BusinessException;
import com.travel.platform.common.ResultCode;
import com.travel.platform.dto.ChangePasswordDTO;
import com.travel.platform.dto.ForgotPasswordDTO;
import com.travel.platform.dto.LoginDTO;
import com.travel.platform.dto.ProfileUpdateDTO;
import com.travel.platform.dto.RegisterDTO;
import com.travel.platform.dto.SmsCodeDTO;
import com.travel.platform.entity.User;
import com.travel.platform.mapper.UserMapper;
import com.travel.platform.service.SmsCodeService;
import com.travel.platform.service.UserService;
import com.travel.platform.util.JwtUtil;
import com.travel.platform.vo.LoginVO;
import com.travel.platform.vo.UserVO;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.concurrent.ThreadLocalRandom;

/**
 * 用户服务实现。
 */
@Service
public class UserServiceImpl implements UserService {

    private final UserMapper userMapper;
    private final JwtUtil jwtUtil;
    private final BCryptPasswordEncoder passwordEncoder;
    private final SmsCodeService smsCodeService;

    public UserServiceImpl(UserMapper userMapper, JwtUtil jwtUtil, BCryptPasswordEncoder passwordEncoder,
                           SmsCodeService smsCodeService) {
        this.userMapper = userMapper;
        this.jwtUtil = jwtUtil;
        this.passwordEncoder = passwordEncoder;
        this.smsCodeService = smsCodeService;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public LoginVO register(RegisterDTO dto) {
        Long count = userMapper.selectCount(
                Wrappers.<User>lambdaQuery().eq(User::getPhone, dto.getPhone()));
        if (count != null && count > 0) {
            throw new BusinessException("该手机号已注册");
        }

        User user = new User();
        user.setPhone(dto.getPhone());
        user.setPassword(passwordEncoder.encode(dto.getPassword()));
        user.setNickname(generateNickname());
        user.setRole("user");
        user.setStatus(1);
        user.setEmailVerified(0);
        user.setGender(0);
        userMapper.insert(user);

        return buildLoginVO(user);
    }

    @Override
    public LoginVO login(LoginDTO dto) {
        User user = userMapper.selectOne(
                Wrappers.<User>lambdaQuery().eq(User::getPhone, dto.getPhone()));
        if (user == null || !passwordEncoder.matches(dto.getPassword(), user.getPassword())) {
            throw new BusinessException("手机号或密码错误");
        }
        if (user.getStatus() != null && user.getStatus() == 0) {
            throw new BusinessException(ResultCode.FORBIDDEN.getCode(), "账号已被禁用");
        }
        return buildLoginVO(user);
    }

    @Override
    public UserVO getProfile(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        return toVO(user);
    }

    @Override
    public UserVO updateProfile(Long userId, ProfileUpdateDTO dto) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        user.setNickname(dto.getNickname());
        user.setAvatar(dto.getAvatar());
        user.setGender(dto.getGender());
        user.setAgeRange(dto.getAgeRange());
        user.setCity(dto.getCity());
        user.setInterestTags(dto.getInterestTags());
        userMapper.updateById(user);

        return toVO(userMapper.selectById(userId));
    }

    @Override
    public String sendSmsCode(String phone) {
        return smsCodeService.generate(phone);
    }

    @Override
    public void forgotPassword(ForgotPasswordDTO dto) {
        User user = userMapper.selectOne(
                Wrappers.<User>lambdaQuery().eq(User::getPhone, dto.getPhone()));
        if (user == null) {
            throw new BusinessException("该手机号未注册");
        }
        smsCodeService.verify(dto.getPhone(), dto.getCode());
        user.setPassword(passwordEncoder.encode(dto.getNewPassword()));
        userMapper.updateById(user);
    }

    @Override
    public void changePassword(Long userId, ChangePasswordDTO dto) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        if (!passwordEncoder.matches(dto.getOldPassword(), user.getPassword())) {
            throw new BusinessException("旧密码错误");
        }
        user.setPassword(passwordEncoder.encode(dto.getNewPassword()));
        userMapper.updateById(user);
    }

    private LoginVO buildLoginVO(User user) {
        LoginVO vo = new LoginVO();
        vo.setToken(jwtUtil.generateToken(user.getId(), user.getRole()));
        vo.setUser(toVO(user));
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

    /** 默认昵称：旅友 + 4 位随机数字 */
    private String generateNickname() {
        return "旅友" + ThreadLocalRandom.current().nextInt(1000, 10000);
    }
}
