package com.jcyunpu.archive.web;

import com.jcyunpu.archive.dto.ArchivePublishRequest;
import com.jcyunpu.archive.dto.SnapshotItemResponse;
import com.jcyunpu.archive.service.ArchiveService;
import com.jcyunpu.common.api.ApiResponse;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** OpenAPI §9 archive / versions */
@RestController
@RequiredArgsConstructor
public class ArchiveController {

  private final ArchiveService archiveService;

  @GetMapping("/api/genealogy/{genealogyId}/versions")
  public ApiResponse<List<SnapshotItemResponse>> listVersions(@PathVariable Long genealogyId) {
    return ApiResponse.ok(archiveService.listVersions(genealogyId));
  }

  @PostMapping("/api/genealogy/{genealogyId}/projects/{projectId}/archive")
  public ApiResponse<SnapshotItemResponse> publish(
      @PathVariable Long genealogyId,
      @PathVariable Long projectId,
      @RequestBody(required = false) ArchivePublishRequest req) {
    return ApiResponse.ok(
        archiveService.publish(genealogyId, projectId, req == null ? new ArchivePublishRequest() : req));
  }
}
