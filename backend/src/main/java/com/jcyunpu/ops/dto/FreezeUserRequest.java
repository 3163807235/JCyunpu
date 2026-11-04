package com.jcyunpu.ops.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class FreezeUserRequest {
  @NotBlank private String reason;
}
