package com.jcyunpu.selfprofile.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ClaimRequest {
  @NotNull private Long personId;

  @Size(max = 200)
  private String note;
}
