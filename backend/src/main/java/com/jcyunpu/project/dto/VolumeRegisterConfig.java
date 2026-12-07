package com.jcyunpu.project.dto;

import lombok.Data;

/** 世系录行款 · family-tree-chart BookLayoutOptions 子集 */
@Data
public class VolumeRegisterConfig {
  private Double nameSize;
  private Double bioSize;
  private Double bioLineSpacing;
  /** normal | bold */
  private String nameFontWeight;
  /** 空=沿用章名字体 */
  private String nameFontFamily;
  /** 空=沿用正文字体 */
  private String bioFontFamily;
}
