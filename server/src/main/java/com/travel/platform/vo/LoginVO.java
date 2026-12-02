package com.travel.platform.vo;

import lombok.Data;

/**
 * 登录/注册返回：JWT token + 用户信息。
 */
@Data
public class LoginVO {

    private String token;

    private UserVO user;
}
