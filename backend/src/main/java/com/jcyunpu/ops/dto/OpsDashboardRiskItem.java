package com.jcyunpu.ops.dto;

import lombok.Builder;
import lombok.Data;

/** 运营工作台风险/异动条目 · 产品 §2.3 后台页面 01 */
@Data
@Builder
public class OpsDashboardRiskItem {
  /** warning | danger | info */
  private String level;
  private String title;
  private String summary;
  /** users | orders | audit */
  private String action;
  private Long count;
}
