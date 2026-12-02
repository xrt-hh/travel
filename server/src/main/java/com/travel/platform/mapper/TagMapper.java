package com.travel.platform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.travel.platform.entity.Tag;
import org.apache.ibatis.annotations.Mapper;

/**
 * 标签 Mapper。
 */
@Mapper
public interface TagMapper extends BaseMapper<Tag> {
}
