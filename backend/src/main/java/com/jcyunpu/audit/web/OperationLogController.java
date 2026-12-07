package com.jcyunpu.audit.web;

import com.jcyunpu.audit.dto.OperationLogItemResponse;
import com.jcyunpu.audit.dto.OperationLogOperatorResponse;
import com.jcyunpu.audit.service.OperationLogService;
import com.jcyunpu.common.api.ApiResponse;
import com.jcyunpu.common.api.PageResult;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 族谱操作日志只读 · OpenAPI §12 */
@RestController
@RequestMapping("/api/genealogy/{genealogyId}/operation-logs")
@RequiredArgsConstructor
public class OperationLogController {

  private final OperationLogService operationLogService;

  @GetMapping
  public ApiResponse<PageResult<OperationLogItemResponse>> list(
      @PathVariable Long genealogyId,
      @RequestParam(required = false, defaultValue = "1") long current,
      @RequestParam(required = false, defaultValue = "10") long size,
      @RequestParam(required = false) String logCategory,
      @RequestParam(required = false) Long operatorUserId,
      @RequestParam(required = false) String startDate,
      @RequestParam(required = false) String endDate,
      @RequestParam(required = false) String keyword) {
    return ApiResponse.ok(
        operationLogService.list(
            genealogyId, current, size, logCategory, operatorUserId, startDate, endDate, keyword));
  }

  /** 筛选下拉：本谱曾出现过的操作人（OpenAPI §12 列表配套） */
  @GetMapping("/operators")
  public ApiResponse<List<OperationLogOperatorResponse>> operators(
      @PathVariable Long genealogyId) {
    return ApiResponse.ok(operationLogService.listOperators(genealogyId));
  }

  @GetMapping("/{logId}")
  public ApiResponse<OperationLogItemResponse> detail(
      @PathVariable Long genealogyId, @PathVariable Long logId) {
    return ApiResponse.ok(operationLogService.detail(genealogyId, logId));
  }
}
