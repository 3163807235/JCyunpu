package com.jcyunpu.explore.web;

import com.jcyunpu.common.api.ApiResponse;
import com.jcyunpu.common.api.PageResult;
import com.jcyunpu.explore.dto.PublicGenealogyCardResponse;
import com.jcyunpu.explore.dto.PublicGenealogyDetailResponse;
import com.jcyunpu.explore.service.PublicExploreService;
import com.jcyunpu.subscription.dto.ExpandPackResponse;
import com.jcyunpu.subscription.dto.PlanOptionResponse;
import com.jcyunpu.subscription.service.CatalogService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 寻根公开 API · OpenAPI §9.1；公开套餐价 · 商品配置映射官网 */
@RestController
@RequestMapping("/api/public")
@RequiredArgsConstructor
public class PublicExploreController {

  private final PublicExploreService publicExploreService;
  private final CatalogService catalogService;

  @GetMapping("/genealogies")
  public ApiResponse<PageResult<PublicGenealogyCardResponse>> list(
      @RequestParam(defaultValue = "1") long current,
      @RequestParam(defaultValue = "12") long size,
      @RequestParam(required = false) String keyword,
      @RequestParam(required = false) String surname) {
    return ApiResponse.ok(publicExploreService.list(current, size, keyword, surname));
  }

  @GetMapping("/genealogies/{id}")
  public ApiResponse<PublicGenealogyDetailResponse> detail(@PathVariable Long id) {
    return ApiResponse.ok(publicExploreService.detail(id));
  }

  /** 官网定价 / 落地页 · 与运营商品配置同价 */
  @GetMapping("/plans")
  public ApiResponse<List<PlanOptionResponse>> plans() {
    return ApiResponse.ok(catalogService.listPlansForSale());
  }

  @GetMapping("/expand-packs")
  public ApiResponse<List<ExpandPackResponse>> expandPacks() {
    return ApiResponse.ok(catalogService.listPacksForSale());
  }
}
