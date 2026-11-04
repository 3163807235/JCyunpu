package com.jcyunpu.share.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class CreateShareLinkRequest {
  /** 天数：7/30/90；0=永久 */
  @NotNull private Integer expireDays;
}
