package com.jcyunpu.ops.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;
import lombok.Data;

@Data
public class GrantOpsAdminRequest {
  @NotBlank private String phone;
  @NotEmpty private List<String> roles;
}
