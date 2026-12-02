package com.travel.platform.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 用户实体。对应表 user。
 * 本阶段仅用于验证 MP 配置与逻辑删除；完整字段映射与业务用法在 P1 补充。
 */
@Data
@TableName(value = "user", autoResultMap = true)
public class User {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String phone;

    private String email;

    private String password;

    private String nickname;

    private String avatar;

    private Integer gender;

    private String ageRange;

    private String city;

    /** 兴趣标签，JSON 列，JacksonTypeHandler 映射为 List<String> */
    @TableField(typeHandler = JacksonTypeHandler.class)
    private List<String> interestTags;

    private String role;

    private Integer emailVerified;

    private Integer status;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;

    /** 逻辑删除：0 正常 1 已删。仅本表与 recruit 表启用软删。 */
    @TableLogic(value = "0", delval = "1")
    private Integer deleted;
}
