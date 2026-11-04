package com.jcyunpu.ops.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class OpsUserItemResponse {
  private Long id;
  private String nickName;
  private String phone;
  private String registeredAt;
  private String planType;
  private String planName;
  private String expireAt;
  private Integer personUsed;
  private Integer personLimit;
  private Integer storageUsedMb;
  private Integer storageLimitMb;
  /** normal | frozen */
  private String status;
  private String freezeReason;
  private String remark;
}
