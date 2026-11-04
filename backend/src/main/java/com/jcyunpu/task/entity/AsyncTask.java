package com.jcyunpu.task.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("async_task")
public class AsyncTask {
  @TableId(type = IdType.AUTO)
  private Long id;
  private String taskType;
  private Long genealogyId;
  private Long projectId;
  /** 0待处理 1进行中 2成功 3失败 */
  private Integer status;
  private String resultPath;
  private String errorMsg;
  private Long createdBy;
  private LocalDateTime createdAt;
  private LocalDateTime updatedAt;
}
