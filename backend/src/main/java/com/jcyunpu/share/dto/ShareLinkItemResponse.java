package com.jcyunpu.share.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class ShareLinkItemResponse {
  private Long id;
  private Long genealogyId;
  private String token;
  private String expireAt;
  private String revokedAt;
  private Long createdBy;
  private String createdAt;
  private Integer accessCount;
  private String lastAccessAt;
}
