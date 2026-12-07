package com.jcyunpu.ops.dto;

import java.util.List;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class OpsAdminItemResponse {
  private Long id;
  private String nickName;
  private String phone;
  private List<String> roles;
  private Integer status;
  private String lastLoginAt;
  private String createdAt;
}
