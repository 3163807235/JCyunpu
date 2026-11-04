package com.jcyunpu.share.web;

import com.jcyunpu.common.api.ApiResponse;
import com.jcyunpu.share.dto.CreateShareLinkRequest;
import com.jcyunpu.share.dto.ShareLinkItemResponse;
import com.jcyunpu.share.dto.SharePublicViewResponse;
import com.jcyunpu.share.service.ShareLinkService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** OpenAPI §9 share-links + 公开只读 */
@RestController
@RequiredArgsConstructor
public class ShareLinkController {

  private final ShareLinkService shareLinkService;

  @GetMapping("/api/genealogy/{genealogyId}/share-links")
  public ApiResponse<List<ShareLinkItemResponse>> list(@PathVariable Long genealogyId) {
    return ApiResponse.ok(shareLinkService.list(genealogyId));
  }

  @PostMapping("/api/genealogy/{genealogyId}/share-links")
  public ApiResponse<ShareLinkItemResponse> create(
      @PathVariable Long genealogyId, @Valid @RequestBody CreateShareLinkRequest req) {
    return ApiResponse.ok(shareLinkService.create(genealogyId, req));
  }

  @DeleteMapping("/api/genealogy/{genealogyId}/share-links/{shareId}")
  public ApiResponse<Void> revoke(@PathVariable Long genealogyId, @PathVariable Long shareId) {
    shareLinkService.revoke(genealogyId, shareId);
    return ApiResponse.ok();
  }

  @GetMapping({"/api/s/{token}", "/api/share/{token}"})
  public ApiResponse<SharePublicViewResponse> publicView(@PathVariable String token) {
    return ApiResponse.ok(shareLinkService.publicView(token));
  }
}
