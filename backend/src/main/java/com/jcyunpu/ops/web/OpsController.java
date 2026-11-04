package com.jcyunpu.ops.web;

import com.jcyunpu.common.api.ApiResponse;
import com.jcyunpu.common.api.PageResult;
import com.jcyunpu.ops.dto.FreezeUserRequest;
import com.jcyunpu.ops.dto.OpsAuditItemResponse;
import com.jcyunpu.ops.dto.OpsDashboardResponse;
import com.jcyunpu.ops.dto.OpsOrderItemResponse;
import com.jcyunpu.ops.dto.OpsUserItemResponse;
import com.jcyunpu.ops.service.OpsService;
import com.jcyunpu.ops.support.AdminGuard;
import com.jcyunpu.recycle.dto.RecyclePurgeResult;
import com.jcyunpu.recycle.service.RecycleBinPurgeService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** OpenAPI §13 ops */
@RestController
@RequestMapping("/api/ops")
@RequiredArgsConstructor
public class OpsController {

  private final OpsService opsService;
  private final AdminGuard adminGuard;
  private final RecycleBinPurgeService recycleBinPurgeService;

  @GetMapping("/dashboard")
  public ApiResponse<OpsDashboardResponse> dashboard() {
    return ApiResponse.ok(opsService.dashboard());
  }

  @GetMapping("/users")
  public ApiResponse<PageResult<OpsUserItemResponse>> users(
      @RequestParam(defaultValue = "1") long current,
      @RequestParam(defaultValue = "10") long size,
      @RequestParam(required = false) String keyword,
      @RequestParam(required = false) String status,
      @RequestParam(required = false) String planType) {
    return ApiResponse.ok(opsService.listUsers(current, size, keyword, status, planType));
  }

  @PostMapping("/users/{id}/freeze")
  public ApiResponse<OpsUserItemResponse> freeze(
      @PathVariable Long id,
      @Valid @RequestBody FreezeUserRequest req,
      HttpServletRequest request) {
    return ApiResponse.ok(
        opsService.freeze(id, req, clientIp(request), request.getHeader("User-Agent")));
  }

  @PostMapping("/users/{id}/unfreeze")
  public ApiResponse<OpsUserItemResponse> unfreeze(
      @PathVariable Long id, HttpServletRequest request) {
    return ApiResponse.ok(
        opsService.unfreeze(id, clientIp(request), request.getHeader("User-Agent")));
  }

  @GetMapping("/orders")
  public ApiResponse<PageResult<OpsOrderItemResponse>> orders(
      @RequestParam(defaultValue = "1") long current,
      @RequestParam(defaultValue = "10") long size,
      @RequestParam(required = false) Integer paymentStatus) {
    return ApiResponse.ok(opsService.listOrders(current, size, paymentStatus));
  }

  @GetMapping("/audit-logs")
  public ApiResponse<PageResult<OpsAuditItemResponse>> auditLogs(
      @RequestParam(defaultValue = "1") long current,
      @RequestParam(defaultValue = "10") long size,
      @RequestParam(required = false) String keyword,
      @RequestParam(required = false) String action) {
    return ApiResponse.ok(opsService.listAudits(current, size, keyword, action));
  }

  /** 手动触发回收站期满清理（产品 §1.3.1；日常由定时任务执行） */
  @PostMapping("/jobs/recycle-purge")
  public ApiResponse<RecyclePurgeResult> recyclePurge() {
    adminGuard.requireAdmin();
    return ApiResponse.ok(recycleBinPurgeService.purgeExpired());
  }

  private static String clientIp(HttpServletRequest request) {
    String xff = request.getHeader("X-Forwarded-For");
    if (xff != null && !xff.isBlank()) {
      return xff.split(",")[0].trim();
    }
    return request.getRemoteAddr();
  }
}
