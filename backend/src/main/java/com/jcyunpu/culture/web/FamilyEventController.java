package com.jcyunpu.culture.web;

import com.jcyunpu.common.api.ApiResponse;
import com.jcyunpu.culture.dto.FamilyEventFormRequest;
import com.jcyunpu.culture.dto.FamilyEventItemResponse;
import com.jcyunpu.culture.service.FamilyEventService;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** OpenAPI §7 家族大事记 */
@RestController
@RequestMapping("/api/genealogy/{genealogyId}/family-events")
@RequiredArgsConstructor
public class FamilyEventController {

  private final FamilyEventService familyEventService;

  @GetMapping
  public ApiResponse<List<FamilyEventItemResponse>> list(
      @PathVariable Long genealogyId,
      @RequestParam(required = false) String eventType,
      @RequestParam(required = false) String keyword) {
    return ApiResponse.ok(familyEventService.list(genealogyId, eventType, keyword));
  }

  @PostMapping
  public ApiResponse<FamilyEventItemResponse> create(
      @PathVariable Long genealogyId, @Valid @RequestBody FamilyEventFormRequest req) {
    return ApiResponse.ok(familyEventService.create(genealogyId, req));
  }

  @PutMapping("/{eventId}")
  public ApiResponse<FamilyEventItemResponse> update(
      @PathVariable Long genealogyId,
      @PathVariable Long eventId,
      @RequestBody FamilyEventFormRequest req) {
    return ApiResponse.ok(familyEventService.update(genealogyId, eventId, req));
  }

  @DeleteMapping("/{eventId}")
  public ApiResponse<Void> delete(@PathVariable Long genealogyId, @PathVariable Long eventId) {
    familyEventService.softDelete(genealogyId, eventId);
    return ApiResponse.ok();
  }
}
