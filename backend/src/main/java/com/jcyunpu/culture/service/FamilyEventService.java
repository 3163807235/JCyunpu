package com.jcyunpu.culture.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jcyunpu.common.context.UserContext;
import com.jcyunpu.common.exception.BizException;
import com.jcyunpu.common.util.DateTimes;
import com.jcyunpu.culture.dto.FamilyEventFormRequest;
import com.jcyunpu.culture.dto.FamilyEventItemResponse;
import com.jcyunpu.culture.entity.FamilyEvent;
import com.jcyunpu.culture.mapper.FamilyEventMapper;
import com.jcyunpu.genealogy.service.GenealogyAccessService;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/** 家族大事记 · 产品 §1.7.7 / OpenAPI §7 */
@Service
@RequiredArgsConstructor
public class FamilyEventService {

  private static final Set<String> EVENT_TYPES =
      Set.of(
          "xiupu",
          "jisi",
          "qianxi",
          "hunjia",
          "sangzang",
          "kekao",
          "fengdeng",
          "zaihuang",
          "jianci",
          "other");

  private final FamilyEventMapper familyEventMapper;
  private final GenealogyAccessService accessService;
  private final ObjectMapper objectMapper;

  public List<FamilyEventItemResponse> list(Long genealogyId, String eventType, String keyword) {
    Long userId = requireUserId();
    accessService.requireActiveAccessible(genealogyId, userId);
    LambdaQueryWrapper<FamilyEvent> q =
        new LambdaQueryWrapper<FamilyEvent>()
            .eq(FamilyEvent::getGenealogyId, genealogyId)
            .eq(FamilyEvent::getIsDeleted, 0)
            .orderByAsc(FamilyEvent::getSortOrder)
            .orderByAsc(FamilyEvent::getId);
    if (StringUtils.hasText(eventType)) {
      q.eq(FamilyEvent::getEventType, eventType.trim().toLowerCase(Locale.ROOT));
    }
    if (StringUtils.hasText(keyword)) {
      String kw = keyword.trim();
      q.and(
          w ->
              w.like(FamilyEvent::getTitle, kw)
                  .or()
                  .like(FamilyEvent::getContent, kw)
                  .or()
                  .like(FamilyEvent::getEventDate, kw));
    }
    return familyEventMapper.selectList(q).stream().map(this::toItem).toList();
  }

  @Transactional
  public FamilyEventItemResponse create(Long genealogyId, FamilyEventFormRequest req) {
    Long userId = requireUserId();
    accessService.requireActiveWritable(genealogyId, userId);
    String title = req.getTitle() == null ? "" : req.getTitle().trim();
    String eventDate = req.getEventDate() == null ? "" : req.getEventDate().trim();
    if (!StringUtils.hasText(title)) {
      throw new BizException(26101, "请填写标题");
    }
    if (!StringUtils.hasText(eventDate)) {
      throw new BizException(26102, "请填写事件日期");
    }
    LocalDateTime now = LocalDateTime.now();
    FamilyEvent row = new FamilyEvent();
    row.setGenealogyId(genealogyId);
    row.setTitle(title);
    row.setEventDate(eventDate);
    row.setEventType(normalizeType(req.getEventType()));
    row.setContent(nullToEmpty(req.getDescription()));
    row.setRelatedPersonIds(writeIds(req.getRelatedPersonIds()));
    row.setRelatedAttachmentIds(null);
    row.setSortOrder(req.getSortOrder() == null ? nextSort(genealogyId) : req.getSortOrder());
    row.setCreatedBy(userId);
    row.setUpdatedBy(userId);
    row.setCreatedAt(now);
    row.setUpdatedAt(now);
    row.setIsDeleted(0);
    familyEventMapper.insert(row);
    return toItem(row);
  }

  @Transactional
  public FamilyEventItemResponse update(Long genealogyId, Long eventId, FamilyEventFormRequest req) {
    Long userId = requireUserId();
    accessService.requireActiveWritable(genealogyId, userId);
    FamilyEvent row = requireEvent(genealogyId, eventId);
    if (req.getTitle() != null) {
      String title = req.getTitle().trim();
      if (!StringUtils.hasText(title)) {
        throw new BizException(26101, "请填写标题");
      }
      row.setTitle(title);
    }
    if (req.getEventDate() != null) {
      String eventDate = req.getEventDate().trim();
      if (!StringUtils.hasText(eventDate)) {
        throw new BizException(26102, "请填写事件日期");
      }
      row.setEventDate(eventDate);
    }
    if (req.getEventType() != null) {
      row.setEventType(normalizeType(req.getEventType()));
    }
    if (req.getDescription() != null) {
      row.setContent(req.getDescription());
    }
    if (req.getRelatedPersonIds() != null) {
      row.setRelatedPersonIds(writeIds(req.getRelatedPersonIds()));
    }
    if (req.getSortOrder() != null) {
      row.setSortOrder(req.getSortOrder());
    }
    row.setUpdatedBy(userId);
    row.setUpdatedAt(LocalDateTime.now());
    familyEventMapper.updateById(row);
    return toItem(row);
  }

  @Transactional
  public void softDelete(Long genealogyId, Long eventId) {
    Long userId = requireUserId();
    accessService.requireActiveWritable(genealogyId, userId);
    requireEvent(genealogyId, eventId);
    int rows = familyEventMapper.markDeleted(eventId, genealogyId, userId, LocalDateTime.now());
    if (rows == 0) {
      throw new BizException(26100, "大事记不存在");
    }
  }

  public FamilyEvent requireById(Long eventId) {
    FamilyEvent row = familyEventMapper.selectById(eventId);
    if (row == null || (row.getIsDeleted() != null && row.getIsDeleted() == 1)) {
      throw new BizException(26100, "大事记不存在");
    }
    return row;
  }

  private FamilyEvent requireEvent(Long genealogyId, Long eventId) {
    FamilyEvent row = requireById(eventId);
    if (!genealogyId.equals(row.getGenealogyId())) {
      throw new BizException(26100, "大事记不存在");
    }
    return row;
  }

  private int nextSort(Long genealogyId) {
    List<FamilyEvent> rows =
        familyEventMapper.selectList(
            new LambdaQueryWrapper<FamilyEvent>()
                .eq(FamilyEvent::getGenealogyId, genealogyId)
                .eq(FamilyEvent::getIsDeleted, 0)
                .orderByDesc(FamilyEvent::getSortOrder)
                .last("LIMIT 1"));
    if (rows.isEmpty() || rows.get(0).getSortOrder() == null) {
      return 1;
    }
    return rows.get(0).getSortOrder() + 1;
  }

  private String normalizeType(String raw) {
    String t = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
    if (!EVENT_TYPES.contains(t)) {
      throw new BizException(26103, "无效的事件类型");
    }
    return t;
  }

  private FamilyEventItemResponse toItem(FamilyEvent row) {
    return FamilyEventItemResponse.builder()
        .id(row.getId())
        .genealogyId(row.getGenealogyId())
        .eventDate(row.getEventDate() == null ? "" : row.getEventDate())
        .eventType(row.getEventType() == null ? "other" : row.getEventType())
        .title(row.getTitle())
        .description(row.getContent() == null ? "" : row.getContent())
        .relatedPersonIds(readIds(row.getRelatedPersonIds()))
        .relatedAttachmentIds(readIds(row.getRelatedAttachmentIds()))
        .sortOrder(row.getSortOrder() == null ? 0 : row.getSortOrder())
        .createdBy(row.getCreatedBy())
        .updatedBy(row.getUpdatedBy())
        .createdAt(DateTimes.format(row.getCreatedAt()))
        .updatedAt(DateTimes.format(row.getUpdatedAt()))
        .deletedAt(null)
        .build();
  }

  private String writeIds(List<Long> ids) {
    if (ids == null) {
      return null;
    }
    try {
      return objectMapper.writeValueAsString(ids);
    } catch (Exception e) {
      throw new BizException(26104, "关联人物格式无效");
    }
  }

  private List<Long> readIds(String json) {
    if (!StringUtils.hasText(json)) {
      return Collections.emptyList();
    }
    try {
      return objectMapper.readValue(json, new TypeReference<List<Long>>() {});
    } catch (Exception e) {
      return Collections.emptyList();
    }
  }

  private static String nullToEmpty(String s) {
    return s == null ? "" : s;
  }

  private Long requireUserId() {
    Long id = UserContext.getUserId();
    if (id == null) {
      throw new BizException(401, "未登录");
    }
    return id;
  }
}
