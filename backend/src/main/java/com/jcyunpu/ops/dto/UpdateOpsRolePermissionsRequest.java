package com.jcyunpu.ops.dto;

import jakarta.validation.constraints.NotNull;
import java.util.List;
import lombok.Data;

@Data
public class UpdateOpsRolePermissionsRequest {
  @NotNull private List<String> permissions;
}
