package com.jcyunpu.chapter.dto;

import jakarta.validation.constraints.NotEmpty;
import java.util.List;
import lombok.Data;

@Data
public class ChapterReorderRequest {
  @NotEmpty(message = "排序列表不能为空")
  private List<Long> orderedIds;
}
