package com.jcyunpu.culture.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("family_event")
public class FamilyEvent {
  @TableId(type = IdType.AUTO)
  private Long id;
  private Long genealogyId;
  private String title;
  private String eventDate;
  private String eventType;
  /** 正文描述（前端 description） */
  private String content;
  /** JSON 数组字符串 */
  private String relatedPersonIds;
  private String relatedAttachmentIds;
  private Integer sortOrder;
  private Integer sourceBatchNo;
  private Long createdBy;
  private Long updatedBy;
  private LocalDateTime createdAt;
  private LocalDateTime updatedAt;
  private Integer isDeleted;
}
