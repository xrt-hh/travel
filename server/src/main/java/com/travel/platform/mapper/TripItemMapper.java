package com.travel.platform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.travel.platform.entity.TripItem;
import org.apache.ibatis.annotations.Mapper;

/**
 * 行程地点项 Mapper。
 */
@Mapper
public interface TripItemMapper extends BaseMapper<TripItem> {
}
