package com.jcyunpu.lock.web;

import com.jcyunpu.common.api.ApiResponse;
import com.jcyunpu.lock.dto.LockHolderResponse;
import com.jcyunpu.lock.dto.LockRequest;
import com.jcyunpu.lock.service.EditLockService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/locks")
@RequiredArgsConstructor
public class LockController {

  private final EditLockService editLockService;

  @PostMapping("/acquire")
  public ApiResponse<LockHolderResponse> acquire(@Valid @RequestBody LockRequest req) {
    return ApiResponse.ok(editLockService.acquire(req));
  }

  @PostMapping("/heartbeat")
  public ApiResponse<LockHolderResponse> heartbeat(@Valid @RequestBody LockRequest req) {
    return ApiResponse.ok(editLockService.heartbeat(req));
  }

  @PostMapping("/release")
  public ApiResponse<Void> release(@Valid @RequestBody LockRequest req) {
    editLockService.release(req);
    return ApiResponse.ok();
  }

  /** P1：拥有者强制接管 */
  @PostMapping("/force-release")
  public ApiResponse<LockHolderResponse> forceRelease(@Valid @RequestBody LockRequest req) {
    return ApiResponse.ok(editLockService.forceRelease(req));
  }

  @GetMapping
  public ApiResponse<LockHolderResponse> status(
      @RequestParam Long genealogyId,
      @RequestParam String resourceType,
      @RequestParam String resourceId) {
    return ApiResponse.ok(editLockService.status(genealogyId, resourceType, resourceId));
  }
}
