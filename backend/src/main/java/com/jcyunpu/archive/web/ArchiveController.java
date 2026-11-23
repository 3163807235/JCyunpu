package com.jcyunpu.archive.web;

import com.jcyunpu.archive.dto.ArchivePublishRequest;
import com.jcyunpu.archive.dto.SnapshotItemResponse;
import com.jcyunpu.archive.service.ArchiveService;
import com.jcyunpu.common.api.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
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
        archiveService.publish(
            genealogyId, projectId, req == null ? new ArchivePublishRequest() : req));
  }

  /** 运营管理员强制删除已归档修谱项目（含快照）· 产品 §3.4 页面 09 例外 */
  @DeleteMapping("/api/genealogy/{genealogyId}/projects/{projectId}/archived")
  public ApiResponse<Void> deleteArchived(
      @PathVariable Long genealogyId,
      @PathVariable Long projectId,
      HttpServletRequest request) {
    archiveService.deleteArchivedProject(
        genealogyId, projectId, clientIp(request), request.getHeader("User-Agent"));
    return ApiResponse.ok(null);
  }

  private static String clientIp(HttpServletRequest request) {
    String xff = request.getHeader("X-Forwarded-For");
    if (StringUtils.hasText(xff)) {
      return xff.split(",")[0].trim();
    }
    String real = request.getHeader("X-Real-IP");
    if (StringUtils.hasText(real)) {
      return real.trim();
    }
    return request.getRemoteAddr();
  }
}
