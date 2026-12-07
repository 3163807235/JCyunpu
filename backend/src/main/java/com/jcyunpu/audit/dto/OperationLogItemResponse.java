package com.jcyunpu.audit.dto;

import java.util.Map;
import lombok.Builder;
import lombok.Data;

/** 对齐前端 Api.OperationLog.Item */
@Data
@Builder
public class OperationLogItemResponse {
  private Long id;
  private Long genealogyId;
  private Long projectId;
  private Long operatorUserId;
  private String operatorName;
  private Long adminUserId;
  private String logCategory;
  private String action;
  private String targetType;
  private Long targetId;
  private String changeSummary;
  private Map<String, Object> changeDetail;
  private String ipAddress;
  private String userAgent;
  private String createdAt;
}
