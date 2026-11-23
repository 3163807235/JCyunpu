package com.jcyunpu.archive.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class SnapshotItemResponse {
  private Long id;
  private Long genealogyId;
  /** 关联修谱项目；运营强制删除按 projectId 清理 */
  private Long projectId;
  private Integer batchNo;
  private String title;
  private String layoutType;
  private Integer pageCount;
  private Integer personCount;
  private Integer chapterCount;
  private Integer relationCount;
  private Integer privacy;
  private String operator;
  private String createdAt;
  private String summary;
}
