package com.jcyunpu.culture.dto;

import jakarta.validation.constraints.NotEmpty;
import java.util.List;
import lombok.Data;

@Data
public class CultureReorderRequest {
  @NotEmpty(message = "排序列表不能为空")
  private List<Long> orderedIds;
}
