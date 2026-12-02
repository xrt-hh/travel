package com.travel.platform.controller;

import com.travel.platform.common.Result;
import com.travel.platform.dto.ForgotPasswordDTO;
import com.travel.platform.dto.LoginDTO;
import com.travel.platform.dto.RegisterDTO;
import com.travel.platform.dto.SmsCodeDTO;
import com.travel.platform.service.UserService;
import com.travel.platform.vo.LoginVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 账号接口：注册、登录（游客可访问，已在拦截器白名单）。
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserService userService;

    public AuthController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping("/register")
    public Result<LoginVO> register(@Valid @RequestBody RegisterDTO dto) {
        return Result.success(userService.register(dto));
    }

    @PostMapping("/login")
    public Result<LoginVO> login(@Valid @RequestBody LoginDTO dto) {
        return Result.success(userService.login(dto));
    }

    @PostMapping("/sms/code")
    public Result<String> sendSmsCode(@Valid @RequestBody SmsCodeDTO dto) {
        return Result.success(userService.sendSmsCode(dto.getPhone()));
    }

    @PostMapping("/password/forgot")
    public Result<Void> forgotPassword(@Valid @RequestBody ForgotPasswordDTO dto) {
        userService.forgotPassword(dto);
        return Result.success();
    }
}
