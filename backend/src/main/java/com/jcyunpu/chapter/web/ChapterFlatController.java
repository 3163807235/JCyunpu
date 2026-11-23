package com.jcyunpu.chapter.web;

import com.jcyunpu.chapter.dto.ChapterFormRequest;
import com.jcyunpu.chapter.dto.ChapterItemResponse;
import com.jcyunpu.chapter.entity.Chapter;
import com.jcyunpu.chapter.service.ChapterService;
import com.jcyunpu.common.api.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 兼容前端仅传 chapterId 的更新/删除 */
@RestController
@RequestMapping("/api/chapters")
@RequiredArgsConstructor
public class ChapterFlatController {

  private final ChapterService chapterService;

  @PutMapping("/{chapterId}")
  public ApiResponse<ChapterItemResponse> update(
      @PathVariable Long chapterId, @RequestBody ChapterFormRequest req) {
    Chapter c = chapterService.requireById(chapterId);
    return ApiResponse.ok(chapterService.update(c.getGenealogyId(), chapterId, req));
  }

  @DeleteMapping("/{chapterId}")
  public ApiResponse<Void> delete(@PathVariable Long chapterId) {
    Chapter c = chapterService.requireById(chapterId);
    chapterService.softDelete(c.getGenealogyId(), chapterId);
    return ApiResponse.ok();
  }
}
