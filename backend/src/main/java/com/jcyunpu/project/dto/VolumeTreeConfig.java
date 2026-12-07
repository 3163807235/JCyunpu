package com.jcyunpu.project.dto;

import lombok.Data;

/** 世系图分幅 · family-tree-chart TreeTileOptions 子集 */
@Data
public class VolumeTreeConfig {
  private Boolean showRank;
  private Boolean showInherit;
  /** full | surname */
  private String spouseFormat;
  private Double gapX;
  private Double gapY;
  private Double mainSize;
  private Double auxSize;
  /** 配偶列距姓名，默认 8 */
  private Integer spGap;
  /** 取景留白，默认 40 */
  private Integer padding;
}
