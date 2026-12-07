package com.jcyunpu.project.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LayoutVolumeConfigResponse {
  private String paper;
  /** 现行一律 mm */
  private String geometryUnit;
  /** 左右边距（mm） */
  private Double margin;
  /** 天头（mm） */
  private Double topMargin;
  /** 地脚（mm） */
  private Double bottomMargin;
  private String bindingType;
  private Integer bindingOffset;
  private Integer stapleCount;
  private Integer sewingHoles;
  private String bodyFontFamily;
  private String titleFontFamily;
  private Double bodySize;
  private Double headingSize;
  private Boolean punctEnable;
  private String punctColor;
  private Integer tocMaxLevel;
  private String compiler;
  private String compileDate;
  private VolumeTreeConfig tree;
  private VolumeRegisterConfig register;
}
