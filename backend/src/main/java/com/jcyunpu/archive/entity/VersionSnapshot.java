package com.jcyunpu.archive.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("version_snapshot")
public class VersionSnapshot {
  @TableId(type = IdType.AUTO)
  private Long id;
  private Long genealogyId;
  private Long projectId;
  private Integer batchNo;
  private String versionName;
  private String layoutType;
  private Integer totalPersons;
  private Integer totalPages;
  private String summary;
  private Long archiveUserId;
  private Long pdfFileId;
  private String dataSnapshotPath;
  private Integer isArchived;
  private LocalDateTime createdAt;
  private LocalDateTime archivedAt;
}
