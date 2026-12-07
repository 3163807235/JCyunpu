package com.jcyunpu.project.dto;

import java.util.List;
import lombok.Builder;
import lombok.Data;

/** 逻辑冲突检测条目 · 产品 §1.4 五维（MVP 基础版仅标黄） */
@Data
@Builder
public class LogicConflictItemResponse {
  /** 稳定键：维度+关联人/关系，用于状态回写 */
  private String key;
  /** era | gap | duplicate | relation | zibei */
  private String dimension;
  private String title;
  private String detail;
  /** open | acked | doubt */
  private String status;
  private List<Long> personIds;
}
