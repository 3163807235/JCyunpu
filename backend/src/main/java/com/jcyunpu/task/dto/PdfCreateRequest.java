package com.jcyunpu.task.dto;

import java.util.List;
import lombok.Data;

/** 前端采集 FamilyTreeVolume.getPageSvg 后提交 · Playwright 成册 */
@Data
public class PdfCreateRequest {
  /** 成册各叶 SVG 标记（必填，真实印刷稿） */
  private List<String> svgPages;

  /** 可选：纸宽 px，默认 1587（A3 横版筒子页） */
  private Integer pageWidthPx;

  /** 可选：纸高 px，默认 1123 */
  private Integer pageHeightPx;
}
