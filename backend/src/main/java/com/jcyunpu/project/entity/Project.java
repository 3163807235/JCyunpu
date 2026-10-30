package com.jcyunpu.project.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("project")
public class Project {
  @TableId(type = IdType.AUTO)
  private Long id;
  private Long genealogyId;
  /** 1 初始修谱 2 续修 */
  private Integer projectType;
  private Integer batchNo;
  private String title;
  private String xiupuYear;
  /** 1–5 五步；简易模式跳过 3 */
  private Integer currentStage;
  private String fanli;
  private Long chiefEditorId;
  private Long baseVersionId;
  private String layoutType;
  /** JSON：yearGanZhi / chiefEditor* / layoutLocked 等扩展 */
  private String layoutConfig;
  private Integer layoutDirty;
  /** JSON 数组：[{phone,displayName}] 本期组编 */
  private String editors;
  private LocalDateTime finalizedAt;
  private LocalDateTime archivedAt;
  private Long createdBy;
  private LocalDateTime createdAt;
  private LocalDateTime updatedAt;
}
