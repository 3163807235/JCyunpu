package com.jcyunpu.share.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("share_link")
public class ShareLink {
  @TableId(type = IdType.AUTO)
  private Long id;
  private Long genealogyId;
  private String token;
  private Long createdBy;
  private LocalDateTime expireAt;
  private LocalDateTime revokedAt;
  private Integer accessCount;
  private LocalDateTime lastAccessAt;
  private LocalDateTime createdAt;
}
