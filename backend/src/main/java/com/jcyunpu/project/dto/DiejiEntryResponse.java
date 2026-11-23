package com.jcyunpu.project.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class DiejiEntryResponse {
  private Integer generation;
  private String title;
  private String body;
}
