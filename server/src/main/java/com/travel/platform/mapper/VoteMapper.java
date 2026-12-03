package com.travel.platform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.travel.platform.entity.Vote;
import org.apache.ibatis.annotations.Mapper;

/**
 * 投票 Mapper。
 */
@Mapper
public interface VoteMapper extends BaseMapper<Vote> {
}
