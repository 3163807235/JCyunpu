package com.jcyunpu.project.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class ReviewDoubtItemResponse {
  private Long id;
  private String nameWei;
  private Integer generation;
  private String reason;
  private String note;
  private Boolean resolved;
}
