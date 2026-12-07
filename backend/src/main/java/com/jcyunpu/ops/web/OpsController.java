package com.jcyunpu.ops.web;

import com.jcyunpu.common.api.ApiResponse;
import com.jcyunpu.common.api.PageResult;
import com.jcyunpu.ops.dto.FreezeUserRequest;
import com.jcyunpu.ops.dto.GrantOpsAdminRequest;
import com.jcyunpu.ops.dto.OpsAdminItemResponse;
import com.jcyunpu.ops.dto.OpsAuditItemResponse;
import com.jcyunpu.ops.dto.OpsCatalogResponse;
import com.jcyunpu.ops.dto.OpsDashboardResponse;
import com.jcyunpu.ops.dto.OpsOrderItemResponse;
import com.jcyunpu.ops.dto.OpsPaymentSettingsResponse;
import com.jcyunpu.ops.dto.OpsRoleItemResponse;
import com.jcyunpu.ops.dto.OpsSettingsResponse;
import com.jcyunpu.ops.dto.OpsUserItemResponse;
import com.jcyunpu.ops.dto.RefundOrderRequest;
import com.jcyunpu.ops.dto.UpdateOpsAdminRequest;
import com.jcyunpu.ops.dto.UpdateOpsCatalogRequest;
import com.jcyunpu.ops.dto.UpdateOpsPaymentSettingsRequest;
import com.jcyunpu.ops.dto.UpdateOpsRolePermissionsRequest;
import com.jcyunpu.ops.dto.UpdateOpsSettingsRequest;
import com.jcyunpu.ops.dto.UpdateRemarkRequest;
import com.jcyunpu.ops.service.OpsRbacService;
import com.jcyunpu.ops.service.OpsService;
import com.jcyunpu.ops.support.AdminGuard;
import com.jcyunpu.platform.service.PlatformSettingService;
import com.jcyunpu.recycle.dto.RecyclePurgeResult;
import com.jcyunpu.recycle.service.RecycleBinPurgeService;
import com.jcyunpu.subscription.service.CatalogService;
import java.util.List;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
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
  private final PlatformSettingService platformSettingService;
  private final CatalogService catalogService;
  private final OpsRbacService opsRbacService;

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
      @RequestParam(required = false) String planType,
      @RequestParam(required = false) String alert) {
    return ApiResponse.ok(opsService.listUsers(current, size, keyword, status, planType, alert));
  }

  @GetMapping("/users/{id}")
  public ApiResponse<OpsUserItemResponse> userDetail(@PathVariable Long id) {
    return ApiResponse.ok(opsService.getUser(id));
  }

  @PutMapping("/users/{id}/remark")
  public ApiResponse<OpsUserItemResponse> userRemark(
      @PathVariable Long id,
      @Valid @RequestBody UpdateRemarkRequest req,
      HttpServletRequest request) {
    return ApiResponse.ok(
        opsService.updateUserRemark(
            id, req.getRemark(), clientIp(request), request.getHeader("User-Agent")));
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
      @RequestParam(required = false) Integer paymentStatus,
      @RequestParam(required = false) String keyword) {
    return ApiResponse.ok(opsService.listOrders(current, size, paymentStatus, keyword));
  }

  @PutMapping("/orders/{id}/remark")
  public ApiResponse<OpsOrderItemResponse> orderRemark(
      @PathVariable Long id,
      @Valid @RequestBody UpdateRemarkRequest req,
      HttpServletRequest request) {
    return ApiResponse.ok(
        opsService.updateOrderRemark(
            id, req.getRemark(), clientIp(request), request.getHeader("User-Agent")));
  }

  @PostMapping("/orders/{id}/refund")
  public ApiResponse<OpsOrderItemResponse> orderRefund(
      @PathVariable Long id,
      @Valid @RequestBody RefundOrderRequest req,
      HttpServletRequest request) {
    return ApiResponse.ok(
        opsService.refundOrder(
            id, req.getReason(), clientIp(request), request.getHeader("User-Agent")));
  }

  @GetMapping("/audit-logs")
  public ApiResponse<PageResult<OpsAuditItemResponse>> auditLogs(
      @RequestParam(defaultValue = "1") long current,
      @RequestParam(defaultValue = "10") long size,
      @RequestParam(required = false) String keyword,
      @RequestParam(required = false) String action) {
    return ApiResponse.ok(opsService.listAudits(current, size, keyword, action));
  }

  /** 平台角色 / 管理员 · v3.1.11 */
  @GetMapping("/roles")
  public ApiResponse<List<OpsRoleItemResponse>> roles() {
    return ApiResponse.ok(opsRbacService.listRoles());
  }

  @PutMapping("/roles/{roleCode}/permissions")
  public ApiResponse<OpsRoleItemResponse> updateRolePermissions(
      @PathVariable String roleCode,
      @Valid @RequestBody UpdateOpsRolePermissionsRequest req,
      HttpServletRequest request) {
    return ApiResponse.ok(
        opsRbacService.updateRolePermissions(
            roleCode, req, clientIp(request), request.getHeader("User-Agent")));
  }

  @GetMapping("/admins")
  public ApiResponse<List<OpsAdminItemResponse>> admins() {
    return ApiResponse.ok(opsRbacService.listAdmins());
  }

  @PostMapping("/admins")
  public ApiResponse<OpsAdminItemResponse> grantAdmin(
      @Valid @RequestBody GrantOpsAdminRequest req, HttpServletRequest request) {
    return ApiResponse.ok(
        opsRbacService.grantAdmin(req, clientIp(request), request.getHeader("User-Agent")));
  }

  @PutMapping("/admins/{id}")
  public ApiResponse<OpsAdminItemResponse> updateAdmin(
      @PathVariable Long id,
      @Valid @RequestBody UpdateOpsAdminRequest req,
      HttpServletRequest request) {
    return ApiResponse.ok(
        opsRbacService.updateAdmin(id, req, clientIp(request), request.getHeader("User-Agent")));
  }

  @PostMapping("/admins/{id}/revoke")
  public ApiResponse<Void> revokeAdmin(@PathVariable Long id, HttpServletRequest request) {
    opsRbacService.revokeAdmin(id, clientIp(request), request.getHeader("User-Agent"));
    return ApiResponse.ok(null);
  }

  /** 商品配置 / 调价 · 产品 §2.3 页面 04 Tab1 */
  @GetMapping("/catalog")
  public ApiResponse<OpsCatalogResponse> catalog() {
    return ApiResponse.ok(catalogService.getOpsCatalog());
  }

  @PutMapping("/catalog")
  public ApiResponse<OpsCatalogResponse> updateCatalog(
      @Valid @RequestBody UpdateOpsCatalogRequest req, HttpServletRequest request) {
    return ApiResponse.ok(
        catalogService.updateOpsCatalog(
            req, clientIp(request), request.getHeader("User-Agent")));
  }

  /** 平台参数 · 产品 §2.3 Tab5 / OpenAPI §13 */
  @GetMapping("/settings")
  public ApiResponse<OpsSettingsResponse> settings() {
    return ApiResponse.ok(platformSettingService.getSettings());
  }

  @PutMapping("/settings")
  public ApiResponse<OpsSettingsResponse> updateSettings(
      @Valid @RequestBody UpdateOpsSettingsRequest req, HttpServletRequest request) {
    return ApiResponse.ok(
        platformSettingService.updateSettings(
            req, clientIp(request), request.getHeader("User-Agent")));
  }

  @GetMapping("/settings/payment")
  public ApiResponse<OpsPaymentSettingsResponse> paymentSettings() {
    return ApiResponse.ok(platformSettingService.getPaymentSettings());
  }

  @PutMapping("/settings/payment")
  public ApiResponse<OpsPaymentSettingsResponse> updatePaymentSettings(
      @Valid @RequestBody UpdateOpsPaymentSettingsRequest req, HttpServletRequest request) {
    return ApiResponse.ok(
        platformSettingService.updatePaymentSettings(
            req, clientIp(request), request.getHeader("User-Agent")));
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
