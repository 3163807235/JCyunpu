package com.jcyunpu.culture.dto;

import java.util.List;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class FamilyEventItemResponse {
  private Long id;
  private Long genealogyId;
  private String eventDate;
  private String eventType;
  private String title;
  private String description;
  private List<Long> relatedPersonIds;
  private List<Long> relatedAttachmentIds;
  private Integer sortOrder;
  private Long createdBy;
  private Long updatedBy;
  private String createdAt;
  private String updatedAt;
  private String deletedAt;
}
