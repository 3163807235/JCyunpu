package com.jcyunpu.person.dto;

import java.util.List;
import lombok.Data;

/** 批量导入行 · 对齐前端 Api.Person.ImportRow / 产品 §1.10.1 */
@Data
public class PersonImportRowRequest {
  private String personNo;
  private PersonFormRequest form;
  private String fatherNo;
  private String motherNo;
  private List<String> spouseNos;
}
