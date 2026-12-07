package com.jcyunpu.culture.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class FamilyRuleItemResponse {
  private Long id;
  private Long genealogyId;
  private String title;
  private String category;
  private String content;
  private String origin;
  private Integer sortOrder;
  private Long createdBy;
  private Long updatedBy;
  private String createdAt;
  private String updatedAt;
  private String deletedAt;
}
