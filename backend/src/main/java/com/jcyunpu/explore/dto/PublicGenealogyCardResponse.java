package com.jcyunpu.explore.dto;

import lombok.Builder;
import lombok.Data;

/** 寻根列表卡片 · 仅公开字段 */
@Data
@Builder
public class PublicGenealogyCardResponse {
  private Long id;
  private String name;
  private String surname;
  private String hallName;
  private String ancestor;
  private Integer publicPersonCount;
}
