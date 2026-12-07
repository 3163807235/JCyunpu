package com.jcyunpu.culture.web;

import com.jcyunpu.common.api.ApiResponse;
import com.jcyunpu.culture.dto.FamilyRuleFormRequest;
import com.jcyunpu.culture.dto.FamilyRuleItemResponse;
import com.jcyunpu.culture.entity.FamilyRule;
import com.jcyunpu.culture.service.FamilyRuleService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 兼容前端仅传 ruleId 的更新/删除 */
@RestController
@RequestMapping("/api/family-rules")
@RequiredArgsConstructor
public class FamilyRuleFlatController {

  private final FamilyRuleService familyRuleService;

  @PutMapping("/{ruleId}")
  public ApiResponse<FamilyRuleItemResponse> update(
      @PathVariable Long ruleId, @RequestBody FamilyRuleFormRequest req) {
    FamilyRule row = familyRuleService.requireById(ruleId);
    return ApiResponse.ok(familyRuleService.update(row.getGenealogyId(), ruleId, req));
  }

  @DeleteMapping("/{ruleId}")
  public ApiResponse<Void> delete(@PathVariable Long ruleId) {
    FamilyRule row = familyRuleService.requireById(ruleId);
    familyRuleService.softDelete(row.getGenealogyId(), ruleId);
    return ApiResponse.ok();
  }
}
