package com.travel.platform.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 成员列表 VO。含成员资料 + 候补名次。
 */
@Data
public class MemberVO {

    private Long id;
    private Long userId;
    private String memberRole;
    private LocalDateTime joinedAt;

    private String nickname;
    private String avatar;
    private Integer gender;
    private String ageRange;
    private String city;

    /** 候补名次（候补角色才有） */
    private Integer queueNo;
}
