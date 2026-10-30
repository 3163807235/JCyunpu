package com.jcyunpu.project.web;

import com.jcyunpu.common.api.ApiResponse;
import com.jcyunpu.genealogy.dto.GenealogyItemResponse;
import com.jcyunpu.genealogy.service.GenealogyService;
import com.jcyunpu.project.dto.ProjectInfoResponse;
import com.jcyunpu.project.dto.ProjectItemResponse;
import com.jcyunpu.project.dto.ProjectSaveRequest;
import com.jcyunpu.project.dto.StageUpdateRequest;
import com.jcyunpu.project.service.ProjectService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** OpenAPI §6 + 前端兼容（active project / stage） */
@RestController
@RequestMapping("/api/genealogy/{genealogyId}")
@RequiredArgsConstructor
public class ProjectController {

  private final ProjectService projectService;
  private final GenealogyService genealogyService;

  @GetMapping("/projects")
  public ApiResponse<List<ProjectItemResponse>> list(@PathVariable Long genealogyId) {
    return ApiResponse.ok(projectService.list(genealogyId));
  }

  @PostMapping("/projects")
  public ApiResponse<ProjectItemResponse> create(
      @PathVariable Long genealogyId, @Valid @RequestBody ProjectSaveRequest req) {
    return ApiResponse.ok(projectService.create(genealogyId, req));
  }

  @GetMapping("/projects/{projectId}")
  public ApiResponse<ProjectItemResponse> get(
      @PathVariable Long genealogyId, @PathVariable Long projectId) {
    return ApiResponse.ok(projectService.get(genealogyId, projectId));
  }

  @PutMapping("/projects/{projectId}")
  public ApiResponse<ProjectItemResponse> update(
      @PathVariable Long genealogyId,
      @PathVariable Long projectId,
      @Valid @RequestBody ProjectSaveRequest req) {
    return ApiResponse.ok(projectService.update(genealogyId, projectId, req));
  }

  @PostMapping("/projects/{projectId}/advance")
  public ApiResponse<ProjectItemResponse> advance(
      @PathVariable Long genealogyId, @PathVariable Long projectId) {
    return ApiResponse.ok(projectService.advance(genealogyId, projectId));
  }

  @PostMapping("/projects/{projectId}/rollback")
  public ApiResponse<ProjectItemResponse> rollback(
      @PathVariable Long genealogyId, @PathVariable Long projectId) {
    return ApiResponse.ok(projectService.rollback(genealogyId, projectId));
  }

  @PostMapping("/projects/{projectId}/layout/lock")
  public ApiResponse<ProjectItemResponse> lockLayout(
      @PathVariable Long genealogyId, @PathVariable Long projectId) {
    return ApiResponse.ok(projectService.lockLayout(genealogyId, projectId));
  }

  @PostMapping("/projects/{projectId}/layout/confirm-dirty")
  public ApiResponse<ProjectItemResponse> confirmDirty(
      @PathVariable Long genealogyId, @PathVariable Long projectId) {
    return ApiResponse.ok(projectService.confirmDirty(genealogyId, projectId));
  }

  /** 前端兼容：当前活跃项目详情（含未创建草稿） */
  @GetMapping("/project")
  public ApiResponse<ProjectInfoResponse> activeInfo(@PathVariable Long genealogyId) {
    return ApiResponse.ok(projectService.getActiveInfo(genealogyId));
  }

  @PutMapping("/project")
  public ApiResponse<ProjectInfoResponse> saveActive(
      @PathVariable Long genealogyId, @Valid @RequestBody ProjectSaveRequest req) {
    return ApiResponse.ok(projectService.saveActive(genealogyId, req));
  }

  @GetMapping("/project/initialized")
  public ApiResponse<Boolean> initialized(@PathVariable Long genealogyId) {
    return ApiResponse.ok(projectService.isInitialized(genealogyId));
  }

  /**
   * 前端兼容：设目标阶段（服务端校验相邻一步）；返回刷新后的族谱详情
   */
  @PutMapping("/stage")
  public ApiResponse<GenealogyItemResponse> updateStage(
      @PathVariable Long genealogyId, @Valid @RequestBody StageUpdateRequest req) {
    projectService.updateStage(genealogyId, req.getStage());
    return ApiResponse.ok(genealogyService.detail(genealogyId));
  }
}
