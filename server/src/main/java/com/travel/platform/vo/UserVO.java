package com.travel.platform.vo;

import lombok.Data;

import java.util.List;

/**
 * 用户视图对象。返回账号标识（id/phone）与个人资料 6 字段。
 */
@Data
public class UserVO {

    private Long id;

    private String phone;

    private String nickname;

    private String avatar;

    private Integer gender;

    private String ageRange;

    private String city;

    private List<String> interestTags;
}
