package com.jcyunpu.attachment.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("attachment")
public class Attachment {
  @TableId(type = IdType.AUTO)
  private Long id;
  private Long genealogyId;
  private Long projectId;
  private String fileName;
  private String fileType;
  private String fileExt;
  private Long fileSize;
  private String storagePath;
  private String thumbnailPath;
  private String attachmentType;
  private String metadata;
  private Long bindPersonId;
  private Long uploadUserId;
  private LocalDateTime createdAt;
  private LocalDateTime updatedAt;
  /**
   * 回收站标记（列 is_deleted）。故意不用属性名 isDeleted，避免命中全局 logic-delete-field，
   * 否则回收站无法查出已软删行；附件软删/恢复/物理删由业务层手动维护。
   */
  @TableField("is_deleted")
  private Integer deletedFlag;
  private LocalDateTime deletedAt;
  /** 回收站期满释额后填充；对象文件可已删除 */
  private LocalDateTime purgedAt;
}
