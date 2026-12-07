package com.jcyunpu.selfprofile.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("person_claim")
public class PersonClaim {
  @TableId(type = IdType.AUTO)
  private Long id;
  private Long genealogyId;
  private Long userId;
  private Long personId;
  private String note;
  /** 0待确认 1通过 2驳回 3撤回 */
  private Integer status;
  private Long reviewedBy;
  private LocalDateTime reviewedAt;
  private LocalDateTime createdAt;
  private LocalDateTime updatedAt;
}
