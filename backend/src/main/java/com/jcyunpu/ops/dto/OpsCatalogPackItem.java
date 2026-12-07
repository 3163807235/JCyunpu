package com.jcyunpu.ops.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class OpsCatalogPackItem {
  private String id;
  private String productType;
  private String name;
  private Integer amount;
  private Boolean enabled;
  private Integer personAdd;
  private Integer storageAddMb;
}
