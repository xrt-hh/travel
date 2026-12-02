package com.travel.platform.service;

import com.travel.platform.dto.ChangePasswordDTO;
import com.travel.platform.dto.ForgotPasswordDTO;
import com.travel.platform.dto.LoginDTO;
import com.travel.platform.dto.ProfileUpdateDTO;
import com.travel.platform.dto.RegisterDTO;
import com.travel.platform.dto.SmsCodeDTO;
import com.travel.platform.vo.LoginVO;
import com.travel.platform.vo.UserVO;

/**
 * 用户服务：注册、登录、个人资料查改。
 */
public interface UserService {

    /** 注册：手机号+密码，成功后自动登录并返回 token */
    LoginVO register(RegisterDTO dto);

    /** 登录：手机号+密码，返回 token */
    LoginVO login(LoginDTO dto);

    /** 获取个人资料 */
    UserVO getProfile(Long userId);

    /** 修改个人资料（6 字段） */
    UserVO updateProfile(Long userId, ProfileUpdateDTO dto);

    /** 发送手机验证码（伪验证，返回验证码） */
    String sendSmsCode(String phone);

    /** 找回密码：手机号验证码重置 */
    void forgotPassword(ForgotPasswordDTO dto);

    /** 修改密码：旧密码校验 + 新密码强度校验 */
    void changePassword(Long userId, ChangePasswordDTO dto);
}
