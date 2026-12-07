package com.jcyunpu.chapter.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.jcyunpu.chapter.dto.ChapterFormRequest;
import com.jcyunpu.chapter.dto.ChapterItemResponse;
import com.jcyunpu.chapter.entity.Chapter;
import com.jcyunpu.chapter.mapper.ChapterMapper;
import com.jcyunpu.common.context.UserContext;
import com.jcyunpu.common.exception.BizException;
import com.jcyunpu.common.util.DateTimes;
import com.jcyunpu.genealogy.service.GenealogyAccessService;
import com.jcyunpu.project.entity.Project;
import com.jcyunpu.project.mapper.ProjectMapper;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 谱书章节 · 产品 §1.7.15 / OpenAPI §7；项目级为主，可挂活跃修谱项目
 */
@Service
@RequiredArgsConstructor
public class ChapterService {

  /** 产品 §1.7.15；封面/扉页/总目/世系图/世系录为成册结构章，均由用户自选 */
  private static final Set<String> TYPES =
      Set.of(
          "cover",
          "title_page",
          "toc",
          "preface",
          "fanli",
          "jiaxun",
          "ciji",
          "yiwen",
          "zhuanji",
          "xing_shi_yuan_liu",
          "tang_hao_qi_yuan",
          "da_shi_ji",
          "tree_diagram",
          "register",
          "postscript",
          "other");

  private final ChapterMapper chapterMapper;
  private final ProjectMapper projectMapper;
  private final GenealogyAccessService accessService;

  public List<ChapterItemResponse> list(Long genealogyId) {
    Long userId = requireUserId();
    accessService.requireActiveAccessible(genealogyId, userId);
    Project active = findActiveProject(genealogyId);
    LambdaQueryWrapper<Chapter> q =
        new LambdaQueryWrapper<Chapter>()
            .eq(Chapter::getGenealogyId, genealogyId)
            .eq(Chapter::getIsDeleted, 0)
            .orderByAsc(Chapter::getSortOrder)
            .orderByAsc(Chapter::getId);
    if (active != null) {
      q.and(
          w ->
              w.isNull(Chapter::getProjectId)
                  .or()
                  .eq(Chapter::getProjectId, active.getId()));
    }
    return chapterMapper.selectList(q).stream().map(this::toItem).toList();
  }

  @Transactional
  public ChapterItemResponse create(Long genealogyId, ChapterFormRequest req) {
    Long userId = requireUserId();
    accessService.requireActiveWritable(genealogyId, userId);
    String type = normalizeType(req.getChapterType());
    String title = req.getTitle() == null ? "" : req.getTitle().trim();
    if (!StringUtils.hasText(title)) {
      throw new BizException(25001, "请填写章节标题");
    }

    Project active = findActiveProject(genealogyId);
    int nextSort = nextSortOrder(genealogyId, active == null ? null : active.getId());
    LocalDateTime now = LocalDateTime.now();
    Chapter c = new Chapter();
    c.setGenealogyId(genealogyId);
    c.setProjectId(active == null ? null : active.getId());
    c.setChapterType(type);
    c.setTitle(title);
    c.setContent(nullToEmpty(req.getContentHtml()));
    c.setSortOrder(req.getSortOrder() == null ? nextSort : req.getSortOrder());
    c.setReviewStatus(0);
    c.setCreatedBy(userId);
    c.setCreatedAt(now);
    c.setUpdatedAt(now);
    c.setIsDeleted(0);
    chapterMapper.insert(c);
    return toItem(c);
  }

  @Transactional
  public ChapterItemResponse update(Long genealogyId, Long chapterId, ChapterFormRequest req) {
    Long userId = requireUserId();
    accessService.requireActiveWritable(genealogyId, userId);
    Chapter c = requireChapter(genealogyId, chapterId);
    if (req.getChapterType() != null) {
      c.setChapterType(normalizeType(req.getChapterType()));
    }
    if (req.getTitle() != null) {
      String title = req.getTitle().trim();
      if (!StringUtils.hasText(title)) {
        throw new BizException(25001, "请填写章节标题");
      }
      c.setTitle(title);
    }
    if (req.getContentHtml() != null) {
      c.setContent(req.getContentHtml());
    }
    if (req.getSortOrder() != null) {
      c.setSortOrder(req.getSortOrder());
    }
    c.setUpdatedAt(LocalDateTime.now());
    chapterMapper.updateById(c);
    return toItem(c);
  }

  @Transactional
  public void softDelete(Long genealogyId, Long chapterId) {
    Long userId = requireUserId();
    accessService.requireActiveWritable(genealogyId, userId);
    requireChapter(genealogyId, chapterId);
    int rows = chapterMapper.markDeleted(chapterId, genealogyId, LocalDateTime.now());
    if (rows == 0) {
      throw new BizException(25000, "章节不存在");
    }
  }

  @Transactional
  public List<ChapterItemResponse> reorder(Long genealogyId, List<Long> orderedIds) {
    Long userId = requireUserId();
    accessService.requireActiveWritable(genealogyId, userId);
    if (orderedIds == null || orderedIds.isEmpty()) {
      throw new BizException(25002, "排序列表不能为空");
    }
    LocalDateTime now = LocalDateTime.now();
    int order = 1;
    for (Long id : orderedIds) {
      if (id == null) {
        continue;
      }
      Chapter c = requireChapter(genealogyId, id);
      c.setSortOrder(order++);
      c.setUpdatedAt(now);
      chapterMapper.updateById(c);
    }
    return list(genealogyId);
  }

  /**
   * 项目启动页凡例权威同步为 Chapter(chapter_type=fanli) · 产品 §3.2
   */
  @Transactional
  public void upsertFanli(Long genealogyId, Long projectId, String fanliHtml, Long userId) {
    if (genealogyId == null || projectId == null || userId == null) {
      return;
    }
    Chapter existing =
        chapterMapper.selectOne(
            new LambdaQueryWrapper<Chapter>()
                .eq(Chapter::getGenealogyId, genealogyId)
                .eq(Chapter::getProjectId, projectId)
                .eq(Chapter::getChapterType, "fanli")
                .eq(Chapter::getIsDeleted, 0)
                .last("LIMIT 1"));
    LocalDateTime now = LocalDateTime.now();
    String content = fanliHtml == null ? "" : fanliHtml;
    if (existing == null) {
      if (!StringUtils.hasText(content)) {
        return;
      }
      Chapter c = new Chapter();
      c.setGenealogyId(genealogyId);
      c.setProjectId(projectId);
      c.setChapterType("fanli");
      c.setTitle("凡例");
      c.setContent(content);
      c.setSortOrder(1);
      c.setReviewStatus(0);
      c.setCreatedBy(userId);
      c.setCreatedAt(now);
      c.setUpdatedAt(now);
      c.setIsDeleted(0);
      chapterMapper.insert(c);
      return;
    }
    existing.setContent(content);
    existing.setUpdatedAt(now);
    chapterMapper.updateById(existing);
  }

  public List<Chapter> listEntitiesForArchive(Long genealogyId, Long projectId) {
    LambdaQueryWrapper<Chapter> q =
        new LambdaQueryWrapper<Chapter>()
            .eq(Chapter::getGenealogyId, genealogyId)
            .eq(Chapter::getIsDeleted, 0)
            .orderByAsc(Chapter::getSortOrder)
            .orderByAsc(Chapter::getId);
    if (projectId != null) {
      q.and(w -> w.isNull(Chapter::getProjectId).or().eq(Chapter::getProjectId, projectId));
    }
    return chapterMapper.selectList(q);
  }

  private Chapter requireChapter(Long genealogyId, Long chapterId) {
    Chapter c = chapterMapper.selectById(chapterId);
    if (c == null
        || !genealogyId.equals(c.getGenealogyId())
        || (c.getIsDeleted() != null && c.getIsDeleted() == 1)) {
      throw new BizException(25000, "章节不存在");
    }
    return c;
  }

  public Chapter requireById(Long chapterId) {
    Chapter c = chapterMapper.selectById(chapterId);
    if (c == null || (c.getIsDeleted() != null && c.getIsDeleted() == 1)) {
      throw new BizException(25000, "章节不存在");
    }
    return c;
  }

  private Project findActiveProject(Long genealogyId) {
    return projectMapper.selectOne(
        new LambdaQueryWrapper<Project>()
            .eq(Project::getGenealogyId, genealogyId)
            .isNull(Project::getArchivedAt)
            .orderByDesc(Project::getBatchNo)
            .orderByDesc(Project::getId)
            .last("LIMIT 1"));
  }

  private int nextSortOrder(Long genealogyId, Long projectId) {
    LambdaQueryWrapper<Chapter> q =
        new LambdaQueryWrapper<Chapter>()
            .eq(Chapter::getGenealogyId, genealogyId)
            .eq(Chapter::getIsDeleted, 0)
            .orderByDesc(Chapter::getSortOrder)
            .last("LIMIT 1");
    if (projectId != null) {
      q.and(w -> w.isNull(Chapter::getProjectId).or().eq(Chapter::getProjectId, projectId));
    }
    Chapter last = chapterMapper.selectOne(q);
    return last == null || last.getSortOrder() == null ? 1 : last.getSortOrder() + 1;
  }

  private String normalizeType(String raw) {
    String type = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
    if (!TYPES.contains(type)) {
      throw new BizException(25003, "不支持的章节类型");
    }
    return type;
  }

  private ChapterItemResponse toItem(Chapter c) {
    return ChapterItemResponse.builder()
        .id(c.getId())
        .genealogyId(c.getGenealogyId())
        .projectId(c.getProjectId())
        .chapterType(c.getChapterType())
        .title(c.getTitle())
        .contentHtml(nullToEmpty(c.getContent()))
        .sortOrder(c.getSortOrder() == null ? 0 : c.getSortOrder())
        .createdAt(DateTimes.format(c.getCreatedAt()))
        .updatedAt(DateTimes.format(c.getUpdatedAt()))
        .build();
  }

  private static String nullToEmpty(String s) {
    return s == null ? "" : s;
  }

  private Long requireUserId() {
    Long userId = UserContext.getUserId();
    if (userId == null) {
      throw new BizException(401, "未登录");
    }
    return userId;
  }
}
