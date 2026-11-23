package com.jcyunpu.ops.dto;

import lombok.Builder;
import lombok.Data;

/** 运营工作台趋势点 · 产品 §2.3 后台页面 01 */
@Data
@Builder
public class OpsDashboardTrendPoint {
  /** yyyy-MM-dd */
  private String date;
  private Long users;
  private Long genealogies;
  private Long orders;
  private Double revenue;
}
