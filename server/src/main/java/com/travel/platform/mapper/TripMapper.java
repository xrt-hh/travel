package com.travel.platform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.travel.platform.entity.Trip;
import org.apache.ibatis.annotations.Mapper;

/**
 * 行程 Mapper。
 */
@Mapper
public interface TripMapper extends BaseMapper<Trip> {
}
