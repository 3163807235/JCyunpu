package com.jcyunpu.platform.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("platform_setting")
public class PlatformSetting {
  @TableId(type = IdType.AUTO)
  private Long id;
  private String settingKey;
  private String settingValue;
  private Long updatedBy;
  private LocalDateTime createdAt;
  private LocalDateTime updatedAt;
}
