package com.jcyunpu.project.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ResolveDoubtRequest {
  /** true=解除存疑通过；false=保留存疑并更新备注 */
  @NotNull
  private Boolean pass;

  private String note;
}
