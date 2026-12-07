package com.jcyunpu.culture.web;

import com.jcyunpu.common.api.ApiResponse;
import com.jcyunpu.culture.dto.FamilyEventFormRequest;
import com.jcyunpu.culture.dto.FamilyEventItemResponse;
import com.jcyunpu.culture.entity.FamilyEvent;
import com.jcyunpu.culture.service.FamilyEventService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 兼容前端仅传 eventId 的更新/删除 */
@RestController
@RequestMapping("/api/family-events")
@RequiredArgsConstructor
public class FamilyEventFlatController {

  private final FamilyEventService familyEventService;

  @PutMapping("/{eventId}")
  public ApiResponse<FamilyEventItemResponse> update(
      @PathVariable Long eventId, @RequestBody FamilyEventFormRequest req) {
    FamilyEvent row = familyEventService.requireById(eventId);
    return ApiResponse.ok(familyEventService.update(row.getGenealogyId(), eventId, req));
  }

  @DeleteMapping("/{eventId}")
  public ApiResponse<Void> delete(@PathVariable Long eventId) {
    FamilyEvent row = familyEventService.requireById(eventId);
    familyEventService.softDelete(row.getGenealogyId(), eventId);
    return ApiResponse.ok();
  }
}
