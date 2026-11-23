package com.jcyunpu.project.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class LayoutTypeRequest {
  @NotBlank
  private String layoutType;
}
