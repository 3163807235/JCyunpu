package com.jcyunpu.recycle.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class RecyclePurgeResult {
  private Integer genealogyCount;
  private Integer personCount;
  private Integer attachmentCount;
  private String cutoff;
}
