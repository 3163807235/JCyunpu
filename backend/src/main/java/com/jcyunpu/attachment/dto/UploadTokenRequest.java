package com.jcyunpu.attachment.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class UploadTokenRequest {
  @NotBlank private String fileName;
  @NotNull @Min(1) private Long fileSize;
  private String mimeType;
  @NotBlank private String attachmentType;
  private Long projectId;
  private Long bindPersonId;
}
