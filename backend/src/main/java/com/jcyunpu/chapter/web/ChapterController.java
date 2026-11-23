package com.jcyunpu.chapter.web;

import com.jcyunpu.chapter.dto.ChapterFormRequest;
import com.jcyunpu.chapter.dto.ChapterItemResponse;
import com.jcyunpu.chapter.dto.ChapterReorderRequest;
import com.jcyunpu.chapter.service.ChapterService;
import com.jcyunpu.common.api.ApiResponse;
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
import org.springframework.web.bind.annotation.RestController;

/** OpenAPI §7 谱书章节 */
@RestController
@RequestMapping("/api/genealogy/{genealogyId}/chapters")
@RequiredArgsConstructor
public class ChapterController {

  private final ChapterService chapterService;

  @GetMapping
  public ApiResponse<List<ChapterItemResponse>> list(@PathVariable Long genealogyId) {
    return ApiResponse.ok(chapterService.list(genealogyId));
  }

  @PostMapping
  public ApiResponse<ChapterItemResponse> create(
      @PathVariable Long genealogyId, @Valid @RequestBody ChapterFormRequest req) {
    return ApiResponse.ok(chapterService.create(genealogyId, req));
  }

  @PutMapping("/{chapterId}")
  public ApiResponse<ChapterItemResponse> update(
      @PathVariable Long genealogyId,
      @PathVariable Long chapterId,
      @RequestBody ChapterFormRequest req) {
    return ApiResponse.ok(chapterService.update(genealogyId, chapterId, req));
  }

  @DeleteMapping("/{chapterId}")
  public ApiResponse<Void> delete(
      @PathVariable Long genealogyId, @PathVariable Long chapterId) {
    chapterService.softDelete(genealogyId, chapterId);
    return ApiResponse.ok();
  }

  @PostMapping("/reorder")
  public ApiResponse<List<ChapterItemResponse>> reorder(
      @PathVariable Long genealogyId, @Valid @RequestBody ChapterReorderRequest req) {
    return ApiResponse.ok(chapterService.reorder(genealogyId, req.getOrderedIds()));
  }
}
