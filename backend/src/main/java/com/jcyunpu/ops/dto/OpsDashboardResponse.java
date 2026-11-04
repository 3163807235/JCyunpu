package com.jcyunpu.ops.dto;

import java.util.Map;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class OpsDashboardResponse {
  private Long userTotal;
  private Long activeGenealogyUsers;
  private Long genealogyTotal;
  private Long personTotal;
  private Double storageUsedMb;
  private Long orderMonthCount;
  private Double orderMonthAmount;
  private Long paidUserCount;
  private Map<Integer, Long> stageCounts;
  private Long expireSoonCount;
  private Long quotaExhaustedCount;
}
