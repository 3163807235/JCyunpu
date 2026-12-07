package com.jcyunpu.ops.dto;

import lombok.Builder;
import lombok.Data;

/** 平台基础参数 · OpenAPI GET /api/ops/settings */
@Data
@Builder
public class OpsSettingsResponse {
  private String platformName;
  private Boolean registerEnabled;
  private Integer trialPersonQuota;
  private Integer defaultStorageMb;
  private String updatedAt;
}
