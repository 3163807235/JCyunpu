package com.jcyunpu.ops.dto;

import java.util.List;
import java.util.Map;
import lombok.Builder;
import lombok.Data;

/** 运营工作台摘要 · OpenAPI §13 / 产品 §2.3 后台页面 01 */
@Data
@Builder
public class OpsDashboardResponse {
  private Long userTotal;
  private Long activeGenealogyUsers;
  private Long genealogyTotal;
  private Long personTotal;
  private Double storageUsedMb;

  private Long orderTodayCount;
  private Double orderTodayAmount;
  private Long orderWeekCount;
  private Double orderWeekAmount;
  private Long orderMonthCount;
  private Double orderMonthAmount;
  private Long paidUserCount;

  private Long projectTotal;
  private Long continuationCount;
  private Map<Integer, Long> stageCounts;

  private Long expireSoonCount;
  private Long quotaExhaustedCount;

  /** 近 14 日趋势 */
  private List<OpsDashboardTrendPoint> trends;
  /** 风险与异动台账 */
  private List<OpsDashboardRiskItem> risks;
}
