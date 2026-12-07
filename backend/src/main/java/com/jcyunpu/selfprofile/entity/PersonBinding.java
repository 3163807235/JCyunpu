package com.jcyunpu.selfprofile.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("person_binding")
public class PersonBinding {
  @TableId(type = IdType.AUTO)
  private Long id;
  private Long genealogyId;
  private Long userId;
  private Long personId;
  private Long boundBy;
  private LocalDateTime boundAt;
  private LocalDateTime createdAt;
}
