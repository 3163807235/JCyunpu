package com.jcyunpu.project.dto;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 对齐前端 Api.Genealogy.ProjectInfo */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProjectInfoResponse {
  private Long id;
  private String name;
  private String yearGanZhi;
  private Integer yearAd;
  private Integer projectType;
  private String fanliHtml;
  private List<String> collabPhones;
  private Boolean chiefEditorByOwner;
  private String chiefEditorName;
  private String chiefEditorPhone;
  private List<ProjectEditorSeat> editors;
  private Boolean initialized;
  private Integer currentStage;
  private Integer layoutDirty;
  private Boolean layoutLocked;
  private String layoutType;
  /** 成册版式参数（layout_config.volume） */
  private LayoutVolumeConfigResponse volumeConfig;
}
