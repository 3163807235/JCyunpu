package com.jcyunpu.ops.dto;

import java.util.List;
import lombok.Data;

@Data
public class UpdateOpsAdminRequest {
  /** 平台运营角色列表（可空表示只改状态） */
  private List<String> roles;
  /** 1 正常 2 禁用 */
  private Integer status;
}
