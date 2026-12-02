package com.travel.platform.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.travel.platform.entity.Tag;
import com.travel.platform.mapper.TagMapper;
import com.travel.platform.service.TagService;
import com.travel.platform.vo.TagVO;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 标签服务实现。
 */
@Service
public class TagServiceImpl implements TagService {

    private final TagMapper tagMapper;

    public TagServiceImpl(TagMapper tagMapper) {
        this.tagMapper = tagMapper;
    }

    @Override
    public List<TagVO> listThemes() {
        LambdaQueryWrapper<Tag> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Tag::getTagType, "theme")
                .eq(Tag::getStatus, 1)
                .orderByAsc(Tag::getSortOrder)
                .orderByAsc(Tag::getId);
        return tagMapper.selectList(wrapper).stream()
                .map(this::toVO)
                .collect(Collectors.toList());
    }

    private TagVO toVO(Tag t) {
        TagVO vo = new TagVO();
        vo.setId(t.getId());
        vo.setName(t.getName());
        vo.setTagType(t.getTagType());
        vo.setColor(t.getColor());
        return vo;
    }
}
