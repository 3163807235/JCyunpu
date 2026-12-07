package com.jcyunpu.person.dto;

import java.util.List;
import lombok.Data;

/** POST /persons/import 请求体 · 前端已解析 Excel 后提交行数据（同步 MVP） */
@Data
public class PersonImportRequest {
  private List<PersonImportRowRequest> rows;
}
