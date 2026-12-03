package com.travel.platform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.travel.platform.entity.VoteOption;
import org.apache.ibatis.annotations.Mapper;

/**
 * 投票候选地点 Mapper。
 */
@Mapper
public interface VoteOptionMapper extends BaseMapper<VoteOption> {
}
