package com.jcyunpu.ops.dto;

import java.util.List;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class OpsCatalogResponse {
  private List<OpsCatalogPlanItem> plans;
  private List<OpsCatalogPackItem> packs;
  private String updatedAt;
}
