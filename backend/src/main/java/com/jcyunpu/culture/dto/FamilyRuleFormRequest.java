package com.jcyunpu.culture.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class FamilyRuleFormRequest {
  @NotBlank(message = "请填写标题")
  private String title;

  @NotBlank(message = "请选择分类")
  private String category;

  @NotBlank(message = "请填写内容")
  private String content;

  private String origin;

  private Integer sortOrder;
}
