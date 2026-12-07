package com.jcyunpu.selfprofile.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("person_self_change")
public class PersonSelfChange {
  @TableId(type = IdType.AUTO)
  private Long id;
  private Long genealogyId;
  private Long userId;
  private Long personId;
  private String nameWei;
  private String nameZi;
  private String nameHao;
  private String xingdi;
  private String zibei;
  private Integer gender;
  private String birthDate;
  private String deathDate;
  private Integer isAlive;
  private String nativePlace;
  private String burialPlace;
  private String biography;
  /** 0待确认 1通过 2驳回 */
  private Integer status;
  private Long reviewedBy;
  private LocalDateTime reviewedAt;
  private LocalDateTime createdAt;
  private LocalDateTime updatedAt;
}
