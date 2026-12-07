package com.jcyunpu.culture.dto;

import jakarta.validation.constraints.NotBlank;
import java.util.List;
import lombok.Data;

@Data
public class FamilyEventFormRequest {
  @NotBlank(message = "请填写事件日期")
  private String eventDate;

  @NotBlank(message = "请选择事件类型")
  private String eventType;

  @NotBlank(message = "请填写标题")
  private String title;

  private String description;

  private List<Long> relatedPersonIds;

  private Integer sortOrder;
}
