package com.jcyunpu.project.dto;

import java.util.List;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class ReviewStateResponse {
  private Boolean finalPassed;
  private String finalPassedAt;
  private List<ReviewLogItemResponse> logs;
}
