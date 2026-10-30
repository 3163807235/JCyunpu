package com.jcyunpu.project.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProjectItemResponse {
  private Long id;
  private Long genealogyId;
  private Integer projectType;
  private Integer batchNo;
  private String title;
  private Integer currentStage;
  private Integer layoutDirty;
  private Boolean layoutLocked;
  private String layoutType;
  private Boolean archived;
  private String createdAt;
  private String updatedAt;
  private String archivedAt;
}
