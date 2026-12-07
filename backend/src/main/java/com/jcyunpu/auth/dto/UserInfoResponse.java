package com.jcyunpu.auth.dto;

import java.util.List;
import lombok.Builder;
import lombok.Data;

/** 对齐前端 Api.Auth.UserInfo */
@Data
@Builder
public class UserInfoResponse {
  private List<String> buttons;
  /** 平台运营权限码并集 · v3.1.11 */
  private List<String> permissions;
  private List<String> roles;
  private Long userId;
  private String userName;
  private String email;
  private String phone;
  private String avatar;
  private String nickName;
  /** 姓名，与昵称分开存 */
  private String realName;
  /** 1男 2女 */
  private String sex;
  private String address;
  private String des;
  /** 注册时间 yyyy-MM-dd HH:mm:ss */
  private String createdAt;
}
