package com.jcyunpu.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** PUT /api/user/profile · 产品 §3.4 页面 14 基本设置 */
@Data
public class UpdateProfileRequest {
  @NotBlank(message = "请输入姓名")
  @Size(min = 2, max = 50, message = "姓名长度在 2 到 50 个字符")
  private String realName;

  @NotBlank(message = "请输入昵称")
  @Size(min = 2, max = 50, message = "昵称长度在 2 到 50 个字符")
  private String nickName;

  @Size(max = 128, message = "邮箱过长")
  private String email;

  @NotBlank(message = "请选择性别")
  private String sex;

  @Size(max = 200, message = "地址过长")
  private String address;

  @Size(max = 500, message = "个人介绍过长")
  private String des;
}
