package com.jcyunpu.ops.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class RefundOrderRequest {
  @NotBlank(message = "退款原因不能为空")
  @Size(max = 256, message = "退款原因不超过 256 字")
  private String reason;
}
