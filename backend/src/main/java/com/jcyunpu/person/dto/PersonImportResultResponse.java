package com.jcyunpu.person.dto;

import java.util.List;
import lombok.Builder;
import lombok.Data;

/** 批量导入结果 · 对齐前端 { success, failed, errors }；部分成功不整单回滚 */
@Data
@Builder
public class PersonImportResultResponse {
  private int success;
  private int failed;
  private List<String> errors;
}
