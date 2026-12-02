package com.travel.platform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.travel.platform.entity.User;

/**
 * 用户 Mapper。继承 BaseMapper 获得通用 CRUD。
 * 已由 MybatisPlusConfig 的 @MapperScan 扫描，无需 @Mapper 注解。
 */
public interface UserMapper extends BaseMapper<User> {
}
