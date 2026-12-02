package com.travel.platform.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.travel.platform.dto.PlaceSearchDTO;
import com.travel.platform.entity.Place;
import com.travel.platform.mapper.PlaceMapper;
import com.travel.platform.service.PlaceService;
import com.travel.platform.vo.PlaceVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 地点服务实现。
 */
@Service
public class PlaceServiceImpl implements PlaceService {

    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 100;

    private final PlaceMapper placeMapper;

    public PlaceServiceImpl(PlaceMapper placeMapper) {
        this.placeMapper = placeMapper;
    }

    @Override
    public Page<PlaceVO> search(PlaceSearchDTO dto) {
        long pageNum = (dto.getPageNum() == null || dto.getPageNum() < 1) ? 1 : dto.getPageNum();
        long pageSize = (dto.getPageSize() == null || dto.getPageSize() < 1) ? DEFAULT_PAGE_SIZE : dto.getPageSize();
        pageSize = Math.min(pageSize, MAX_PAGE_SIZE);

        LambdaQueryWrapper<Place> wrapper = new LambdaQueryWrapper<>();
        wrapper.like(StringUtils.hasText(dto.getName()), Place::getName, dto.getName())
                .like(StringUtils.hasText(dto.getCity()), Place::getCity, dto.getCity())
                .eq(StringUtils.hasText(dto.getPlaceType()), Place::getPlaceType, dto.getPlaceType())
                .orderByAsc(Place::getId);

        Page<Place> placePage = placeMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);

        Page<PlaceVO> voPage = new Page<>(placePage.getCurrent(), placePage.getSize(), placePage.getTotal());
        voPage.setRecords(placePage.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return voPage;
    }

    private PlaceVO toVO(Place p) {
        PlaceVO vo = new PlaceVO();
        vo.setId(p.getId());
        vo.setName(p.getName());
        vo.setCity(p.getCity());
        vo.setProvince(p.getProvince());
        vo.setPlaceType(p.getPlaceType());
        vo.setTags(splitTags(p.getTags()));
        vo.setAvgCost(p.getAvgCost());
        vo.setDurationMin(p.getDurationMin());
        vo.setDescription(p.getDescription());
        vo.setLng(p.getLng());
        vo.setLat(p.getLat());
        return vo;
    }

    private List<String> splitTags(String tags) {
        if (tags == null || tags.isBlank()) {
            return List.of();
        }
        return Arrays.stream(tags.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());
    }
}
