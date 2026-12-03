package com.travel.platform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.travel.platform.entity.VoteBallot;
import org.apache.ibatis.annotations.Mapper;

/**
 * 投票记录 Mapper。
 */
@Mapper
public interface VoteBallotMapper extends BaseMapper<VoteBallot> {
}
