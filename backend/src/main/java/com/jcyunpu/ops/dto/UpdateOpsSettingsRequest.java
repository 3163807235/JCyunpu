package com.jcyunpu.ops.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class UpdateOpsSettingsRequest {
  @Size(max = 64)
  private String platformName;

  private Boolean registerEnabled;

  @Min(1)
  @Max(100000)
  private Integer trialPersonQuota;

  @Min(1)
  @Max(1024 * 1024)
  private Integer defaultStorageMb;
}
