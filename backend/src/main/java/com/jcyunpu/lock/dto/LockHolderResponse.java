package com.jcyunpu.lock.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class LockHolderResponse {
  private Long genealogyId;
  private String resourceType;
  private String resourceId;
  private Long userId;
  private String userName;
  private String acquiredAt;
  private String expireAt;
  /** 当前请求用户是否持锁 */
  private Boolean heldByMe;
}
