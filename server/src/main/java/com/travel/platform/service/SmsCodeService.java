package com.travel.platform.service;

import com.travel.platform.common.BusinessException;
import org.springframework.stereotype.Component;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 手机验证码服务（伪验证，无真实短信）。
 * 验证码存内存，6 位数字，5 分钟过期，校验成功后一次性删除。
 * 计划范围边界已排除真实短信推送，故验证码直接返回给调用方展示，用于演示「找回密码」流程。
 */
@Component
public class SmsCodeService {

    /** 验证码有效期：5 分钟 */
    private static final long EXPIRE_MILLIS = 5 * 60 * 1000L;

    private static class CodeEntry {
        final String code;
        final long expireAt;

        CodeEntry(String code, long expireAt) {
            this.code = code;
            this.expireAt = expireAt;
        }
    }

    private final ConcurrentHashMap<String, CodeEntry> store = new ConcurrentHashMap<>();

    /**
     * 生成并存储验证码，返回验证码本身（伪验证：调用方直接展示）。
     */
    public String generate(String phone) {
        String code = String.format("%06d", ThreadLocalRandom.current().nextInt(0, 1000000));
        store.put(phone, new CodeEntry(code, System.currentTimeMillis() + EXPIRE_MILLIS));
        return code;
    }

    /**
     * 校验验证码。错误可重试（不删除）；过期清理；校验成功一次性删除。
     */
    public void verify(String phone, String code) {
        CodeEntry entry = store.get(phone);
        if (entry == null) {
            throw new BusinessException("验证码不存在或已失效，请重新获取");
        }
        if (System.currentTimeMillis() > entry.expireAt) {
            store.remove(phone);
            throw new BusinessException("验证码已过期，请重新获取");
        }
        if (!entry.code.equals(code)) {
            throw new BusinessException("验证码错误");
        }
        store.remove(phone);
    }
}
