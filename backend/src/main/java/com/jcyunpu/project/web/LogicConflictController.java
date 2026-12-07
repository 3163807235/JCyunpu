package com.jcyunpu.project.web;

import com.jcyunpu.common.api.ApiResponse;
import com.jcyunpu.project.dto.LogicConflictItemResponse;
import com.jcyunpu.project.dto.LogicConflictListResponse;
import com.jcyunpu.project.dto.LogicConflictStatusRequest;
import com.jcyunpu.project.service.LogicConflictService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 逻辑冲突检测 · 产品 §1.4 / OpenAPI §6
 *
 * <p>挂在族谱下同步计算；状态写入活跃项目 layout_config。
 */
@RestController
@RequestMapping("/api/genealogy/{genealogyId}/logic-conflicts")
@RequiredArgsConstructor
public class LogicConflictController {

  private final LogicConflictService logicConflictService;

  @GetMapping
  public ApiResponse<LogicConflictListResponse> list(@PathVariable Long genealogyId) {
    return ApiResponse.ok(logicConflictService.list(genealogyId));
  }

  @PatchMapping("/{conflictKey}")
  public ApiResponse<LogicConflictItemResponse> updateStatus(
      @PathVariable Long genealogyId,
      @PathVariable String conflictKey,
      @Valid @RequestBody LogicConflictStatusRequest req) {
    return ApiResponse.ok(logicConflictService.updateStatus(genealogyId, conflictKey, req));
  }
}
