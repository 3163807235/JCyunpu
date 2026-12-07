package com.jcyunpu.project.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class LogicConflictStatusRequest {
  /** open | acked | doubt */
  @NotBlank
  private String status;
}
