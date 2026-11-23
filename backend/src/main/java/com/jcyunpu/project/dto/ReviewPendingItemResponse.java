package com.jcyunpu.project.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class ReviewPendingItemResponse {
  private String id;
  private String targetType;
  private Long targetId;
  private String title;
  private String detail;
  private Integer status;
}
