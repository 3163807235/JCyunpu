package com.jcyunpu.platform.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("platform_role")
public class PlatformRole {
  @TableId(type = IdType.AUTO)
  private Long id;
  private String roleCode;
  private String name;
  private String description;
  private String permissions;
  private Integer builtin;
  private Integer status;
  private LocalDateTime createdAt;
  private LocalDateTime updatedAt;
}
