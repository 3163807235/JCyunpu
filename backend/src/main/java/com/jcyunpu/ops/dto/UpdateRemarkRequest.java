package com.jcyunpu.ops.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class UpdateRemarkRequest {
  @Size(max = 512, message = "备注不超过 512 字")
  private String remark;
}
