package com.travel.platform.common;

/**
 * 密码强度策略（对齐计划 8.3 质量门禁：长度 ≥ 8 且含字母与数字）。
 * 注册 / 修改密码 / 找回密码三处统一复用。
 */
public final class PasswordPolicy {

    /** 8-32 位，且同时包含字母和数字 */
    public static final String REGEX = "^(?=.*[A-Za-z])(?=.*\\d).{8,32}$";

    public static final String MESSAGE = "密码需 8-32 位，且同时包含字母和数字";

    private PasswordPolicy() {
    }
}
