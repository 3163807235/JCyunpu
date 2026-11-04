package com.jcyunpu.task.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class TaskItemResponse {
  private Long id;
  private Long genealogyId;
  private Long projectId;
  private String taskType;
  /** running | done | failed */
  private String status;
  private Integer progress;
  private String downloadUrl;
  private String errorMsg;
  private String createdAt;
  private String finishedAt;
}
