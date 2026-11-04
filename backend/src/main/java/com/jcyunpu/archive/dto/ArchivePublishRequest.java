package com.jcyunpu.archive.dto;

import lombok.Data;

@Data
public class ArchivePublishRequest {
  /** 公示范围：1私密 2族内 3公开；空则不改族谱 privacy */
  private Integer privacy;
  /** 本版增补概况 */
  private String summary;
}
