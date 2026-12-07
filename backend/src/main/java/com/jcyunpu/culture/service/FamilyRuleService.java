package com.jcyunpu.culture.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.jcyunpu.common.context.UserContext;
import com.jcyunpu.common.exception.BizException;
import com.jcyunpu.common.util.DateTimes;
import com.jcyunpu.culture.dto.FamilyRuleFormRequest;
import com.jcyunpu.culture.dto.FamilyRuleItemResponse;
import com.jcyunpu.culture.entity.FamilyRule;
import com.jcyunpu.culture.mapper.FamilyRuleMapper;
import com.jcyunpu.genealogy.service.GenealogyAccessService;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/** 家规家训 · 产品 §1.7.8 / OpenAPI §7 */
@Service
@RequiredArgsConstructor
public class FamilyRuleService {

  private static final Set<String> CATEGORIES =
      Set.of("zuxun", "jiagui", "jiaxun", "zugui", "jielv");

  private final FamilyRuleMapper familyRuleMapper;
  private final GenealogyAccessService accessService;

  public List<FamilyRuleItemResponse> list(Long genealogyId) {
    Long userId = requireUserId();
    accessService.requireActiveAccessible(genealogyId, userId);
    return familyRuleMapper
        .selectList(
            new LambdaQueryWrapper<FamilyRule>()
                .eq(FamilyRule::getGenealogyId, genealogyId)
                .eq(FamilyRule::getIsDeleted, 0)
                .orderByAsc(FamilyRule::getSortOrder)
                .orderByAsc(FamilyRule::getId))
        .stream()
        .map(this::toItem)
        .toList();
  }

  @Transactional
  public FamilyRuleItemResponse create(Long genealogyId, FamilyRuleFormRequest req) {
    Long userId = requireUserId();
    accessService.requireActiveWritable(genealogyId, userId);
    String title = req.getTitle() == null ? "" : req.getTitle().trim();
    String content = req.getContent() == null ? "" : req.getContent().trim();
    if (!StringUtils.hasText(title)) {
      throw new BizException(26001, "请填写标题");
    }
    if (!StringUtils.hasText(content)) {
      throw new BizException(26002, "请填写内容");
    }
    String category = normalizeCategory(req.getCategory());
    LocalDateTime now = LocalDateTime.now();
    FamilyRule row = new FamilyRule();
    row.setGenealogyId(genealogyId);
    row.setTitle(title);
    row.setCategory(category);
    row.setContent(content);
    row.setOrigin(trimToNull(req.getOrigin()));
    row.setSortOrder(req.getSortOrder() == null ? nextSort(genealogyId) : req.getSortOrder());
    row.setCreatedBy(userId);
    row.setUpdatedBy(userId);
    row.setCreatedAt(now);
    row.setUpdatedAt(now);
    row.setIsDeleted(0);
    familyRuleMapper.insert(row);
    return toItem(row);
  }

  @Transactional
  public FamilyRuleItemResponse update(Long genealogyId, Long ruleId, FamilyRuleFormRequest req) {
    Long userId = requireUserId();
    accessService.requireActiveWritable(genealogyId, userId);
    FamilyRule row = requireRule(genealogyId, ruleId);
    if (req.getTitle() != null) {
      String title = req.getTitle().trim();
      if (!StringUtils.hasText(title)) {
        throw new BizException(26001, "请填写标题");
      }
      row.setTitle(title);
    }
    if (req.getCategory() != null) {
      row.setCategory(normalizeCategory(req.getCategory()));
    }
    if (req.getContent() != null) {
      String content = req.getContent().trim();
      if (!StringUtils.hasText(content)) {
        throw new BizException(26002, "请填写内容");
      }
      row.setContent(content);
    }
    if (req.getOrigin() != null) {
      row.setOrigin(trimToNull(req.getOrigin()));
    }
    if (req.getSortOrder() != null) {
      row.setSortOrder(req.getSortOrder());
    }
    row.setUpdatedBy(userId);
    row.setUpdatedAt(LocalDateTime.now());
    familyRuleMapper.updateById(row);
    return toItem(row);
  }

  @Transactional
  public void softDelete(Long genealogyId, Long ruleId) {
    Long userId = requireUserId();
    accessService.requireActiveWritable(genealogyId, userId);
    requireRule(genealogyId, ruleId);
    int rows = familyRuleMapper.markDeleted(ruleId, genealogyId, userId, LocalDateTime.now());
    if (rows == 0) {
      throw new BizException(26000, "家规家训不存在");
    }
  }

  @Transactional
  public List<FamilyRuleItemResponse> reorder(Long genealogyId, List<Long> orderedIds) {
    Long userId = requireUserId();
    accessService.requireActiveWritable(genealogyId, userId);
    if (orderedIds == null || orderedIds.isEmpty()) {
      throw new BizException(26003, "排序列表不能为空");
    }
    LocalDateTime now = LocalDateTime.now();
    int order = 1;
    for (Long id : orderedIds) {
      if (id == null) {
        continue;
      }
      FamilyRule row = requireRule(genealogyId, id);
      row.setSortOrder(order++);
      row.setUpdatedBy(userId);
      row.setUpdatedAt(now);
      familyRuleMapper.updateById(row);
    }
    return list(genealogyId);
  }

  public FamilyRule requireById(Long ruleId) {
    FamilyRule row = familyRuleMapper.selectById(ruleId);
    if (row == null || (row.getIsDeleted() != null && row.getIsDeleted() == 1)) {
      throw new BizException(26000, "家规家训不存在");
    }
    return row;
  }

  private FamilyRule requireRule(Long genealogyId, Long ruleId) {
    FamilyRule row = requireById(ruleId);
    if (!genealogyId.equals(row.getGenealogyId())) {
      throw new BizException(26000, "家规家训不存在");
    }
    return row;
  }

  private int nextSort(Long genealogyId) {
    List<FamilyRule> rows =
        familyRuleMapper.selectList(
            new LambdaQueryWrapper<FamilyRule>()
                .eq(FamilyRule::getGenealogyId, genealogyId)
                .eq(FamilyRule::getIsDeleted, 0)
                .orderByDesc(FamilyRule::getSortOrder)
                .last("LIMIT 1"));
    if (rows.isEmpty() || rows.get(0).getSortOrder() == null) {
      return 1;
    }
    return rows.get(0).getSortOrder() + 1;
  }

  private String normalizeCategory(String raw) {
    String c = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
    if (!CATEGORIES.contains(c)) {
      throw new BizException(26004, "无效的家规分类");
    }
    return c;
  }

  private FamilyRuleItemResponse toItem(FamilyRule row) {
    return FamilyRuleItemResponse.builder()
        .id(row.getId())
        .genealogyId(row.getGenealogyId())
        .title(row.getTitle())
        .category(row.getCategory())
        .content(row.getContent() == null ? "" : row.getContent())
        .origin(row.getOrigin() == null ? "" : row.getOrigin())
        .sortOrder(row.getSortOrder() == null ? 0 : row.getSortOrder())
        .createdBy(row.getCreatedBy())
        .updatedBy(row.getUpdatedBy())
        .createdAt(DateTimes.format(row.getCreatedAt()))
        .updatedAt(DateTimes.format(row.getUpdatedAt()))
        .deletedAt(null)
        .build();
  }

  private static String trimToNull(String s) {
    if (s == null) {
      return null;
    }
    String t = s.trim();
    return t.isEmpty() ? null : t;
  }

  private Long requireUserId() {
    Long id = UserContext.getUserId();
    if (id == null) {
      throw new BizException(401, "未登录");
    }
    return id;
  }
}
