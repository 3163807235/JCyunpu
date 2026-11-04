package com.jcyunpu.audit.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("operation_log")
public class OperationLog {
  @TableId(type = IdType.AUTO)
  private Long id;
  private Long genealogyId;
  private Long projectId;
  private Long operatorUserId;
  private Long adminUserId;
  private String logCategory;
  private String action;
  private String targetType;
  private Long targetId;
  private String changeSummary;
  private String changeDetail;
  private String ipAddress;
  private String userAgent;
  private LocalDateTime createdAt;
}
