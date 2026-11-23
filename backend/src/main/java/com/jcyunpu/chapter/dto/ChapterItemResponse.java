package com.jcyunpu.chapter.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class ChapterItemResponse {
  private Long id;
  private Long genealogyId;
  private Long projectId;
  private String chapterType;
  private String title;
  private String contentHtml;
  private Integer sortOrder;
  private String createdAt;
  private String updatedAt;
}
