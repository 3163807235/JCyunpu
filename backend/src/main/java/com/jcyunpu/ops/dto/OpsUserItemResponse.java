package com.jcyunpu.ops.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class OpsUserItemResponse {
  private Long id;
  private String nickName;
  private String phone;
  /** 个人中心邮箱；列表昵称列副文案 */
  private String email;
  /** 头像 URL；空则前端用默认头像 */
  private String avatarUrl;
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
