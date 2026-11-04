package com.jcyunpu.attachment.dto;

import java.util.Map;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UploadTokenResponse {
  private String uploadUrl;
  private String objectKey;
  private Integer expiresIn;
  private Map<String, String> headers;
  /** PUT | POST */
  private String method;
}
