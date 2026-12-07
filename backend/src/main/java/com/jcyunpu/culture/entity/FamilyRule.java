package com.jcyunpu.culture.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("family_rule")
public class FamilyRule {
  @TableId(type = IdType.AUTO)
  private Long id;
  private Long genealogyId;
  private String title;
  private String category;
  private String content;
  private String origin;
  private Integer sortOrder;
  private Integer sourceBatchNo;
  private Long createdBy;
  private Long updatedBy;
  private LocalDateTime createdAt;
  private LocalDateTime updatedAt;
  private Integer isDeleted;
}
