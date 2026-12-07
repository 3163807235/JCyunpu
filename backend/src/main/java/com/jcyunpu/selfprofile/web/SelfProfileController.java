package com.jcyunpu.selfprofile.web;

import com.jcyunpu.common.api.ApiResponse;
import com.jcyunpu.selfprofile.dto.ClaimRequest;
import com.jcyunpu.selfprofile.dto.SelfProfileUpdateRequest;
import com.jcyunpu.selfprofile.dto.SelfProfileViews.Candidate;
import com.jcyunpu.selfprofile.dto.SelfProfileViews.ChangeItem;
import com.jcyunpu.selfprofile.dto.SelfProfileViews.ClaimItem;
import com.jcyunpu.selfprofile.dto.SelfProfileViews.Profile;
import com.jcyunpu.selfprofile.dto.SelfProfileViews.SaveResult;
import com.jcyunpu.selfprofile.service.SelfProfileService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 本人认领 · 专题 v0.1 §6 */
@RestController
@RequestMapping("/api/genealogy/{id}/self-profile")
@RequiredArgsConstructor
public class SelfProfileController {

  private final SelfProfileService selfProfileService;

  @GetMapping
  public ApiResponse<Profile> mine(@PathVariable("id") Long genealogyId) {
    return ApiResponse.ok(selfProfileService.mine(genealogyId));
  }

  @GetMapping("/candidates")
  public ApiResponse<List<Candidate>> candidates(
      @PathVariable("id") Long genealogyId, @RequestParam(required = false) String keyword) {
    return ApiResponse.ok(selfProfileService.candidates(genealogyId, keyword));
  }

  @PostMapping("/claims")
  public ApiResponse<ClaimItem> submit(
      @PathVariable("id") Long genealogyId, @Valid @RequestBody ClaimRequest req) {
    return ApiResponse.ok(selfProfileService.submitClaim(genealogyId, req));
  }

  @PostMapping("/unbind")
  public ApiResponse<Void> unbind(
      @PathVariable("id") Long genealogyId,
      @RequestParam(required = false) Long userId) {
    selfProfileService.unbind(genealogyId, userId);
    return ApiResponse.ok();
  }

  @PutMapping
  public ApiResponse<SaveResult> save(
      @PathVariable("id") Long genealogyId, @Valid @RequestBody SelfProfileUpdateRequest req) {
    return ApiResponse.ok(selfProfileService.save(genealogyId, req));
  }

  @GetMapping("/claims")
  public ApiResponse<List<ClaimItem>> claims(@PathVariable("id") Long genealogyId) {
    return ApiResponse.ok(selfProfileService.listClaims(genealogyId));
  }

  @PostMapping("/claims/{claimId}/approve")
  public ApiResponse<Void> approveClaim(
      @PathVariable("id") Long genealogyId, @PathVariable Long claimId) {
    selfProfileService.approveClaim(genealogyId, claimId);
    return ApiResponse.ok();
  }

  @PostMapping("/claims/{claimId}/reject")
  public ApiResponse<Void> rejectClaim(
      @PathVariable("id") Long genealogyId, @PathVariable Long claimId) {
    selfProfileService.rejectClaim(genealogyId, claimId);
    return ApiResponse.ok();
  }

  @GetMapping("/changes")
  public ApiResponse<List<ChangeItem>> changes(@PathVariable("id") Long genealogyId) {
    return ApiResponse.ok(selfProfileService.listChanges(genealogyId));
  }

  @PostMapping("/changes/{changeId}/approve")
  public ApiResponse<Void> approveChange(
      @PathVariable("id") Long genealogyId, @PathVariable Long changeId) {
    selfProfileService.approveChange(genealogyId, changeId);
    return ApiResponse.ok();
  }

  @PostMapping("/changes/{changeId}/reject")
  public ApiResponse<Void> rejectChange(
      @PathVariable("id") Long genealogyId, @PathVariable Long changeId) {
    selfProfileService.rejectChange(genealogyId, changeId);
    return ApiResponse.ok();
  }
}
