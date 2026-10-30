package com.jcyunpu.lock.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class LockRequest {
  @NotNull private Long genealogyId;
  /** person / chapter / family_event / family_rule / text */
  @NotBlank private String resourceType;
  @NotBlank private String resourceId;
}
