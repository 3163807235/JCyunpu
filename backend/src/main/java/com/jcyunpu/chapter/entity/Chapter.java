package com.jcyunpu.chapter.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("chapter")
public class Chapter {
  @TableId(type = IdType.AUTO)
  private Long id;
  private Long genealogyId;
  private Long projectId;
  private String title;
  private String chapterType;
  private String content;
  private String author;
  private Integer sortOrder;
  private Integer reviewStatus;
  private String reviewNote;
  private Integer sourceBatchNo;
  private Long createdBy;
  private LocalDateTime createdAt;
  private LocalDateTime updatedAt;
  private Integer isDeleted;
}
