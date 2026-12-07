package com.jcyunpu.project.dto;

import lombok.Data;

/** 成册版式参数 · 写入 layout_config.volume · 产品 §1.12 / §3.4 */
@Data
public class LayoutVolumeConfigRequest {
  /** a3_landscape | a4_landscape */
  private String paper;

  /**
   * 几何单位：mm（现行）| px（历史）。缺省视为历史 px，normalize 时换算为 mm。
   * 边距字段在 mm 下表示毫米；bindingOffset 始终为 mm。
   */
  private String geometryUnit;

  /** 左右边距（mm） */
  private Double margin;
  /** 天头（mm） */
  private Double topMargin;
  /** 地脚（mm） */
  private Double bottomMargin;
  /** none | staple | sewing | perfect · family-tree-chart BindingType */
  private String bindingType;
  /** 装订线离书脊中心偏移 mm，0–15 */
  private Integer bindingOffset;
  /** 骑马钉数量 2–5 */
  private Integer stapleCount;
  /** 锁线槽孔数量 3–12 */
  private Integer sewingHoles;
  /** 正文字体族 CSS font-family；空=系统默认；不存字体文件 */
  private String bodyFontFamily;
  /** 章名/谱名字体族 CSS font-family；空=系统默认 */
  private String titleFontFamily;
  private Double bodySize;
  private Double headingSize;
  private Boolean punctEnable;
  /** 句读点颜色 #RRGGBB */
  private String punctColor;
  /** 0=仅章，1=章+节 */
  private Integer tocMaxLevel;
  private String compiler;
  private String compileDate;
  private VolumeTreeConfig tree;
  private VolumeRegisterConfig register;
}
