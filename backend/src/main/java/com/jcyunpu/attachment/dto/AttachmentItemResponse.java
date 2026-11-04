package com.jcyunpu.attachment.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AttachmentItemResponse {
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
  private Long bindPersonId;
  private Long uploadUserId;
  private String uploaderName;
  /** 限时下载/预览地址 */
  private String downloadUrl;
  private String createdAt;
  private String updatedAt;
  private String deletedAt;
}
