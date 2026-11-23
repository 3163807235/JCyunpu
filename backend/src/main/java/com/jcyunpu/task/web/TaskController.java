package com.jcyunpu.task.web;

import com.jcyunpu.common.api.ApiResponse;
import com.jcyunpu.task.dto.PdfCreateRequest;
import com.jcyunpu.task.dto.TaskItemResponse;
import com.jcyunpu.task.service.PdfExportService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** OpenAPI §9 pdf + tasks */
@RestController
@RequiredArgsConstructor
public class TaskController {

  private final PdfExportService pdfExportService;

  @PostMapping("/api/genealogy/{genealogyId}/projects/{projectId}/pdf")
  public ApiResponse<TaskItemResponse> createPdf(
      @PathVariable Long genealogyId,
      @PathVariable Long projectId,
      @RequestBody(required = false) PdfCreateRequest body) {
    return ApiResponse.ok(pdfExportService.createPdf(genealogyId, projectId, body));
  }

  @GetMapping("/api/genealogy/{genealogyId}/pdf-jobs")
  public ApiResponse<List<TaskItemResponse>> listPdfJobs(@PathVariable Long genealogyId) {
    return ApiResponse.ok(pdfExportService.listPdfJobs(genealogyId));
  }

  @GetMapping("/api/tasks/{taskId}")
  public ApiResponse<TaskItemResponse> get(@PathVariable Long taskId) {
    return ApiResponse.ok(pdfExportService.get(taskId));
  }

  @GetMapping("/api/tasks/{taskId}/download")
  public ResponseEntity<Resource> download(@PathVariable Long taskId) {
    Resource body = pdfExportService.openResult(taskId);
    return ResponseEntity.ok()
        .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"export-" + taskId + ".pdf\"")
        .contentType(MediaType.APPLICATION_PDF)
        .body(body);
  }
}
