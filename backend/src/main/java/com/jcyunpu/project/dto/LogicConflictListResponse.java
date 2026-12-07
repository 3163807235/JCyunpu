package com.jcyunpu.project.dto;

import java.util.List;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class LogicConflictListResponse {
  private Long genealogyId;
  private Integer total;
  private Integer openCount;
  private Integer ackedCount;
  private Integer doubtCount;
  /** MVP 基础版：冲突不阻断终审 */
  private Boolean blocksFinalPass;
  private List<LogicConflictItemResponse> items;
}
