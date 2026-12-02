package com.travel.platform.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 个人资料修改入参（6 字段）：昵称 / 头像 / 性别 / 年龄段 / 常驻城市 / 兴趣标签。
 */
@Data
public class ProfileUpdateDTO {

    @NotBlank(message = "昵称不能为空")
    @Size(max = 32, message = "昵称最长 32 字")
    private String nickname;

    private String avatar;

    /** 性别：1男 2女 0未填 */
    private Integer gender;

    private String ageRange;

    private String city;

    private List<String> interestTags;
}
