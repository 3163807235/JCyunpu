package com.jcyunpu.explore.dto;

import java.util.List;
import java.util.Map;
import lombok.Builder;
import lombok.Data;

/** 寻根公开详情 · 产品 §1.8 访客脱敏 + 只读世系 */
@Data
@Builder
public class PublicGenealogyDetailResponse {
  private Map<String, Object> genealogy;
  private List<Map<String, Object>> persons;
  /** 可见人物之间的父子/配偶关系，供世系图 */
  private List<Map<String, Object>> relations;
  private Boolean readonly;
}
