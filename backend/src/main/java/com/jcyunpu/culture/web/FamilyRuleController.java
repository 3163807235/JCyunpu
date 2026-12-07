package com.jcyunpu.culture.web;

import com.jcyunpu.common.api.ApiResponse;
import com.jcyunpu.culture.dto.CultureReorderRequest;
import com.jcyunpu.culture.dto.FamilyRuleFormRequest;
import com.jcyunpu.culture.dto.FamilyRuleItemResponse;
import com.jcyunpu.culture.service.FamilyRuleService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** OpenAPI §7 家规家训 */
@RestController
@RequestMapping("/api/genealogy/{genealogyId}/family-rules")
@RequiredArgsConstructor
public class FamilyRuleController {

  private final FamilyRuleService familyRuleService;

  @GetMapping
  public ApiResponse<List<FamilyRuleItemResponse>> list(@PathVariable Long genealogyId) {
    return ApiResponse.ok(familyRuleService.list(genealogyId));
  }

  @PostMapping
  public ApiResponse<FamilyRuleItemResponse> create(
      @PathVariable Long genealogyId, @Valid @RequestBody FamilyRuleFormRequest req) {
    return ApiResponse.ok(familyRuleService.create(genealogyId, req));
  }

  @PutMapping("/{ruleId}")
  public ApiResponse<FamilyRuleItemResponse> update(
      @PathVariable Long genealogyId,
      @PathVariable Long ruleId,
      @RequestBody FamilyRuleFormRequest req) {
    return ApiResponse.ok(familyRuleService.update(genealogyId, ruleId, req));
  }

  @DeleteMapping("/{ruleId}")
  public ApiResponse<Void> delete(@PathVariable Long genealogyId, @PathVariable Long ruleId) {
    familyRuleService.softDelete(genealogyId, ruleId);
    return ApiResponse.ok();
  }

  @PostMapping("/reorder")
  public ApiResponse<List<FamilyRuleItemResponse>> reorder(
      @PathVariable Long genealogyId, @Valid @RequestBody CultureReorderRequest req) {
    return ApiResponse.ok(familyRuleService.reorder(genealogyId, req.getOrderedIds()));
  }
}
