package com.jcyunpu.chapter.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class ChapterFormRequest {
  @NotBlank(message = "请选择章节类型")
  private String chapterType;

  @NotBlank(message = "请填写章节标题")
  private String title;

  /** 前端字段名 contentHtml，入库 content */
  private String contentHtml;

  private Integer sortOrder;
}
