package com.jcyunpu.project.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ReviewPersonRequest {
  /** 0未审 1通过 2存疑 3待整改 */
  @NotNull
  @Min(0)
  @Max(3)
  private Integer status;

  private String note;
}
