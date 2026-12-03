package com.travel.platform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.travel.platform.entity.RollbackRequest;
import org.apache.ibatis.annotations.Mapper;

/**
 * 回滚申请 Mapper。
 */
@Mapper
public interface RollbackRequestMapper extends BaseMapper<RollbackRequest> {
}
