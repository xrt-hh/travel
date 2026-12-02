package com.travel.platform.controller;

import com.travel.platform.common.Result;
import com.travel.platform.service.TagService;
import com.travel.platform.vo.TagVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 标签接口。
 */
@RestController
@RequestMapping("/api/tag")
public class TagController {

    private final TagService tagService;

    public TagController(TagService tagService) {
        this.tagService = tagService;
    }

    /**
     * 主题标签列表（标签云）。游客可读，作为列表页筛选维度来源。
     */
    @GetMapping("/list")
    public Result<List<TagVO>> list() {
        return Result.success(tagService.listThemes());
    }
}
