package com.jcyunpu.attachment.web;

import com.jcyunpu.attachment.dto.AttachmentItemResponse;
import com.jcyunpu.attachment.dto.ConfirmAttachmentRequest;
import com.jcyunpu.attachment.dto.UploadTokenRequest;
import com.jcyunpu.attachment.dto.UploadTokenResponse;
import com.jcyunpu.attachment.service.AttachmentService;
import com.jcyunpu.common.api.ApiResponse;
import com.jcyunpu.common.api.PageResult;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.io.IOException;
import java.io.InputStream;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** OpenAPI §8 + 回收站恢复/彻底删除 + local 上传字节 */
@RestController
@RequestMapping("/api/genealogy/{genealogyId}/attachments")
@RequiredArgsConstructor
public class AttachmentController {

  private final AttachmentService attachmentService;

  @PostMapping("/upload-token")
  public ApiResponse<UploadTokenResponse> uploadToken(
      @PathVariable Long genealogyId, @Valid @RequestBody UploadTokenRequest req) {
    return ApiResponse.ok(attachmentService.createUploadToken(genealogyId, req));
  }

  /** local 模式：带 Authorization 的 PUT 二进制 */
  @PostMapping(value = "/upload-bytes", consumes = MediaType.ALL_VALUE)
  public ApiResponse<Void> uploadBytes(
      @PathVariable Long genealogyId,
      @RequestParam String ticket,
      HttpServletRequest request)
      throws IOException {
    long len = request.getContentLengthLong();
    try (InputStream in = request.getInputStream()) {
      attachmentService.uploadBytes(genealogyId, ticket, in, Math.max(len, 0));
    }
    return ApiResponse.ok();
  }

  /** 兼容 PUT */
  @org.springframework.web.bind.annotation.PutMapping(
      value = "/upload-bytes",
      consumes = MediaType.ALL_VALUE)
  public ApiResponse<Void> uploadBytesPut(
      @PathVariable Long genealogyId,
      @RequestParam String ticket,
      HttpServletRequest request)
      throws IOException {
    return uploadBytes(genealogyId, ticket, request);
  }

  @PostMapping("/confirm")
  public ApiResponse<AttachmentItemResponse> confirm(
      @PathVariable Long genealogyId, @Valid @RequestBody ConfirmAttachmentRequest req) {
    return ApiResponse.ok(attachmentService.confirm(genealogyId, req));
  }

  @GetMapping
  public ApiResponse<PageResult<AttachmentItemResponse>> list(
      @PathVariable Long genealogyId,
      @RequestParam(required = false, defaultValue = "1") long current,
      @RequestParam(required = false, defaultValue = "20") long size,
      @RequestParam(required = false) String keyword,
      @RequestParam(required = false) String attachmentType,
      @RequestParam(required = false) String fileType,
      @RequestParam(required = false, defaultValue = "active") String scope) {
    return ApiResponse.ok(
        attachmentService.list(
            genealogyId, current, size, keyword, attachmentType, fileType, scope));
  }

  @GetMapping("/{attachmentId}")
  public ApiResponse<AttachmentItemResponse> detail(
      @PathVariable Long genealogyId, @PathVariable Long attachmentId) {
    return ApiResponse.ok(attachmentService.detail(genealogyId, attachmentId));
  }

  @GetMapping("/{attachmentId}/download")
  public ResponseEntity<Resource> download(
      @PathVariable Long genealogyId, @PathVariable Long attachmentId) {
    AttachmentItemResponse meta = attachmentService.detail(genealogyId, attachmentId);
    Resource body = attachmentService.openLocalFile(genealogyId, attachmentId);
    return ResponseEntity.ok()
        .header(
            HttpHeaders.CONTENT_DISPOSITION,
            "attachment; filename=\"" + meta.getFileName().replace("\"", "") + "\"")
        .contentType(MediaType.APPLICATION_OCTET_STREAM)
        .body(body);
  }

  @DeleteMapping("/{attachmentId}")
  public ApiResponse<Void> softDelete(
      @PathVariable Long genealogyId, @PathVariable Long attachmentId) {
    attachmentService.softDelete(genealogyId, attachmentId);
    return ApiResponse.ok();
  }

  @PostMapping("/{attachmentId}/restore")
  public ApiResponse<Void> restore(
      @PathVariable Long genealogyId, @PathVariable Long attachmentId) {
    attachmentService.restore(genealogyId, attachmentId);
    return ApiResponse.ok();
  }

  @DeleteMapping("/{attachmentId}/purge")
  public ApiResponse<Void> purge(
      @PathVariable Long genealogyId, @PathVariable Long attachmentId) {
    attachmentService.purge(genealogyId, attachmentId);
    return ApiResponse.ok();
  }
}
