package com.jcyunpu.ops.dto;

import java.util.List;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class OpsRoleItemResponse {
  private String roleCode;
  private String name;
  private String description;
  private List<String> permissions;
  private Boolean builtin;
  private Boolean editable;
}
