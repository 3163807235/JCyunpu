package com.jcyunpu.audit.dto;

import lombok.Builder;
import lombok.Data;

/** 对齐前端 Api.OperationLog.OperatorOption */
@Data
@Builder
public class OperationLogOperatorResponse {
  private Long userId;
  private String displayName;
}
