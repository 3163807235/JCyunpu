package com.jcyunpu.project.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class ReviewLogItemResponse {
  private Long id;
  private Long genealogyId;
  private String action;
  private String target;
  private String remark;
  private String before;
  private String after;
  private String operator;
  private String createdAt;
}
