package com.jcyunpu.project.dto;

import jakarta.validation.constraints.NotBlank;
import java.util.List;
import lombok.Data;

@Data
public class ProjectSaveRequest {
  @NotBlank(message = "请填写项目名称")
  private String name;

  private String yearGanZhi;
  private Integer yearAd;
  /** 1 初始 2 续修；MVP 仅 1 */
  private Integer projectType;
  private String fanliHtml;
  private Boolean chiefEditorByOwner;
  private String chiefEditorName;
  private String chiefEditorPhone;
  private List<ProjectEditorSeat> editors;
  /** 兼容旧字段 */
  private List<String> collabPhones;
  /** 显式保存即视为已创建；默认 true */
  private Boolean initialized;
}
