-- =====================================================
-- 管理员账号种子数据（演示用）
-- 账号：admin / admin123456（role=admin，全局唯一管理员角色）
-- 密码为 BCrypt 哈希（admin123456），与 user 表登录校验一致
-- 幂等：先删同 phone 再插入，可重复执行
-- =====================================================
USE travel_bishe;
DELETE FROM `user` WHERE phone = 'admin';
INSERT INTO `user` (phone, password, nickname, role, status, email_verified, gender)
VALUES ('admin', '$2a$10$iH8JKzN6eeFJAL2Udp.3cuvw3A.IyaYxm10yMQ2HmerK4AhpLdQie', '平台管理员', 'admin', 1, 0, 0);
