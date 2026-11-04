package com.jcyunpu.ops.dto;

import java.util.Map;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class OpsAuditItemResponse {
  private Long id;
  private String adminName;
  private String action;
  private String targetType;
  private Long targetId;
  private String summary;
  private Map<String, Object> detail;
  private String ipAddress;
  private String createdAt;
}
