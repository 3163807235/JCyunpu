package com.jcyunpu.relationship.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.jcyunpu.common.context.UserContext;
import com.jcyunpu.common.exception.BizException;
import com.jcyunpu.common.util.DateTimes;
import com.jcyunpu.genealogy.service.GenealogyAccessService;
import com.jcyunpu.person.entity.Person;
import com.jcyunpu.person.mapper.PersonMapper;
import com.jcyunpu.genealogy.entity.Genealogy;
import com.jcyunpu.project.service.ProjectService;
import com.jcyunpu.selfprofile.service.KinshipScopeService;
import com.jcyunpu.relationship.dto.RelationCreateRequest;
import com.jcyunpu.relationship.dto.RelationItemResponse;
import com.jcyunpu.relationship.entity.Relationship;
import com.jcyunpu.relationship.mapper.RelationshipMapper;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class RelationshipService {

  private static final Set<String> FATHER_TYPES =
      Set.of("father", "sifu", "jiantiao", "jifu", "yifu");
  /** 判定子孙时含母系，避免「儿子当爹」绕开父系边 */
  private static final Set<String> PARENT_TYPES =
      Set.of("father", "sifu", "jiantiao", "jifu", "yifu", "mother");
  private static final Set<String> ALL_TYPES =
      Set.of(
          "father",
          "sifu",
          "jiantiao",
          "jifu",
          "yifu",
          "mother",
          "spouse",
          "zhuixu",
          "chuji");

  private final RelationshipMapper relationshipMapper;
  private final PersonMapper personMapper;
  private final GenealogyAccessService accessService;
  private final ProjectService projectService;
  private final KinshipScopeService kinshipScopeService;

  public List<RelationItemResponse> list(Long genealogyId) {
    Long userId = requireUserId();
    Genealogy g = accessService.requireActiveAccessible(genealogyId, userId);
    Set<Long> window = kinshipScopeService.memberWindow(g, userId);
    return relationshipMapper
        .selectList(
            new LambdaQueryWrapper<Relationship>()
                .eq(Relationship::getGenealogyId, genealogyId)
                .eq(Relationship::getIsDeleted, 0)
                .orderByDesc(Relationship::getId))
        .stream()
        .filter(
            r ->
                window == null
                    || (window.contains(r.getFromPersonId()) && window.contains(r.getToPersonId())))
        .map(this::toResponse)
        .toList();
  }

  @Transactional
  public List<RelationItemResponse> create(RelationCreateRequest req) {
    Long userId = requireUserId();
    Long genealogyId = req.getGenealogyId();
    accessService.requireActiveWritable(genealogyId, userId);
    String relType = normalizeType(req.getRelType());
    if (req.getFromPersonId().equals(req.getToPersonId())) {
      throw new BizException(24001, "不能与自己建立关系");
    }
    requireActivePerson(genealogyId, req.getFromPersonId());
    requireActivePerson(genealogyId, req.getToPersonId());
    assertNotExists(genealogyId, req.getFromPersonId(), req.getToPersonId(), relType);
    if (FATHER_TYPES.contains(relType) || "mother".equals(relType)) {
      assertNotDescentCycle(genealogyId, req.getFromPersonId(), req.getToPersonId());
    }
    if (FATHER_TYPES.contains(relType)) {
      assertFatherGender(genealogyId, req.getToPersonId());
    }

    LocalDateTime now = LocalDateTime.now();
    List<RelationItemResponse> out = new ArrayList<>();
    Relationship base = insertOne(genealogyId, req.getFromPersonId(), req.getToPersonId(), relType, req.getRemark(), userId, now);
    out.add(toResponse(base));

    if ("spouse".equals(relType) || "zhuixu".equals(relType)) {
      assertNotExists(genealogyId, req.getToPersonId(), req.getFromPersonId(), relType);
      Relationship reverse =
          insertOne(
              genealogyId,
              req.getToPersonId(),
              req.getFromPersonId(),
              relType,
              req.getRemark(),
              userId,
              now);
      out.add(toResponse(reverse));
    }
    // §1.4：关系变更关联重置审核 + 排版脏标记
    resetPersonsReview(genealogyId, req.getFromPersonId(), req.getToPersonId());
    projectService.onLivePersonChanged(genealogyId);
    return out;
  }

  @Transactional
  public void deleteById(Long relationId) {
    Relationship r = relationshipMapper.selectById(relationId);
    if (r == null) {
      if (alreadyDeleted(relationId, null)) {
        return;
      }
      throw new BizException(24002, "关系不存在");
    }
    delete(r.getGenealogyId(), relationId);
  }

  @Transactional
  public void delete(Long genealogyId, Long relationId) {
    Long userId = requireUserId();
    accessService.requireActiveWritable(genealogyId, userId);
    Relationship r = relationshipMapper.selectById(relationId);
    if (r == null) {
      // 配偶边成对删除：先删的一侧会把反向边一并软删，前端再删反向 id 时视为已完成
      if (alreadyDeleted(relationId, genealogyId)) {
        return;
      }
      throw new BizException(24002, "关系不存在");
    }
    if (!genealogyId.equals(r.getGenealogyId())) {
      throw new BizException(24002, "关系不存在");
    }
    LocalDateTime now = LocalDateTime.now();
    softDelete(r, userId, now);

    if ("spouse".equals(r.getRelType()) || "zhuixu".equals(r.getRelType())) {
      Relationship reverse =
          relationshipMapper.selectOne(
              new LambdaQueryWrapper<Relationship>()
                  .eq(Relationship::getGenealogyId, genealogyId)
                  .eq(Relationship::getFromPersonId, r.getToPersonId())
                  .eq(Relationship::getToPersonId, r.getFromPersonId())
                  .eq(Relationship::getRelType, r.getRelType())
                  .eq(Relationship::getIsDeleted, 0)
                  .last("LIMIT 1"));
      if (reverse != null) {
        softDelete(reverse, userId, now);
      }
    }
    resetPersonsReview(genealogyId, r.getFromPersonId(), r.getToPersonId());
    projectService.onLivePersonChanged(genealogyId);
  }

  /** 更改父节点：软删旧父类边，新建 father 边 */
  @Transactional
  public List<RelationItemResponse> setFather(Long genealogyId, Long childId, Long fatherId, String remark) {
    Long userId = requireUserId();
    accessService.requireActiveWritable(genealogyId, userId);
    if (childId.equals(fatherId)) {
      throw new BizException(24001, "不能与自己建立关系");
    }
    requireActivePerson(genealogyId, childId);
    requireActivePerson(genealogyId, fatherId);
    assertFatherGender(genealogyId, fatherId);
    assertNotDescentCycle(genealogyId, childId, fatherId);

    LocalDateTime now = LocalDateTime.now();
    List<Relationship> olds =
        relationshipMapper.selectList(
            new LambdaQueryWrapper<Relationship>()
                .eq(Relationship::getGenealogyId, genealogyId)
                .eq(Relationship::getFromPersonId, childId)
                .eq(Relationship::getIsDeleted, 0)
                .in(Relationship::getRelType, FATHER_TYPES));
    for (Relationship old : olds) {
      softDelete(old, userId, now);
    }

    Relationship created =
        insertOne(genealogyId, childId, fatherId, "father", remark, userId, now);
    resetPersonsReview(genealogyId, childId, fatherId);
    projectService.onLivePersonChanged(genealogyId);
    return List.of(toResponse(created));
  }

  /**
   * 父不可是子本人或其子孙，否则形成「子为父」环路。
   *
   * @param childId 子
   * @param parentId 拟设的父/母
   */
  public void assertNotDescentCycle(Long genealogyId, Long childId, Long parentId) {
    if (childId.equals(parentId)) {
      throw new BizException(24001, "不能与自己建立关系");
    }
    if (collectDescendantIds(genealogyId, childId).contains(parentId)) {
      throw new BizException(24010, "不能将子孙设为父/母，会形成世系环路");
    }
  }

  public boolean hasFatherLink(Long genealogyId, Long personId) {
    Long c =
        relationshipMapper.selectCount(
            new LambdaQueryWrapper<Relationship>()
                .eq(Relationship::getGenealogyId, genealogyId)
                .eq(Relationship::getFromPersonId, personId)
                .eq(Relationship::getIsDeleted, 0)
                .in(Relationship::getRelType, FATHER_TYPES));
    return c != null && c > 0;
  }

  /** 子树（含本人）全部子孙 id */
  public Set<Long> collectSelfAndDescendantIds(Long genealogyId, Long personId) {
    Set<Long> ids = collectDescendantIds(genealogyId, personId);
    ids.add(personId);
    return ids;
  }

  private Set<Long> collectDescendantIds(Long genealogyId, Long personId) {
    List<Relationship> rels =
        relationshipMapper.selectList(
            new LambdaQueryWrapper<Relationship>()
                .eq(Relationship::getGenealogyId, genealogyId)
                .eq(Relationship::getIsDeleted, 0)
                .in(Relationship::getRelType, PARENT_TYPES));
    Map<Long, List<Long>> childrenOf = new HashMap<>();
    for (Relationship r : rels) {
      childrenOf
          .computeIfAbsent(r.getToPersonId(), k -> new ArrayList<>())
          .add(r.getFromPersonId());
    }
    Set<Long> out = new HashSet<>();
    Queue<Long> q = new ArrayDeque<>();
    List<Long> direct = childrenOf.get(personId);
    if (direct != null) {
      q.addAll(direct);
    }
    while (!q.isEmpty()) {
      Long id = q.poll();
      if (!out.add(id)) {
        continue;
      }
      List<Long> kids = childrenOf.get(id);
      if (kids != null) {
        q.addAll(kids);
      }
    }
    return out;
  }

  private void assertFatherGender(Long genealogyId, Long fatherId) {
    Person father = personMapper.selectById(fatherId);
    if (father == null || !genealogyId.equals(father.getGenealogyId())) {
      throw new BizException(23001, "人物不存在");
    }
    if (father.getGender() != null && father.getGender() == 2) {
      throw new BizException(24012, "生父不能为女性");
    }
  }

  /** §1.4：关系变更时 from/to 人物若已通过则重置审核 */
  private void resetPersonsReview(Long genealogyId, Long fromId, Long toId) {
    Integer stage = projectService.currentStageOf(genealogyId);
    if (stage == null || (stage != 3 && stage != 4)) {
      return;
    }
    LocalDateTime now = LocalDateTime.now();
    // 勿用 List.of：人物软删时 toId 常为 null，List.of 会 NPE
    Long[] ids = {fromId, toId};
    for (Long pid : ids) {
      if (pid == null) continue;
      Person p = personMapper.selectById(pid);
      if (p == null || !genealogyId.equals(p.getGenealogyId())) continue;
      if (p.getReviewStatus() != null && p.getReviewStatus() == 1) {
        p.setReviewStatus(0);
        p.setUpdatedAt(now);
        personMapper.updateById(p);
      }
    }
  }

  private Relationship insertOne(
      Long genealogyId,
      Long from,
      Long to,
      String relType,
      String remark,
      Long userId,
      LocalDateTime now) {
    Relationship r = new Relationship();
    r.setGenealogyId(genealogyId);
    r.setFromPersonId(from);
    r.setToPersonId(to);
    r.setRelType(relType);
    r.setIsPrimary(1);
    r.setRemark(trimToNull(remark));
    r.setCreatedBy(userId);
    r.setUpdatedBy(userId);
    r.setCreatedAt(now);
    r.setUpdatedAt(now);
    r.setIsDeleted(0);
    relationshipMapper.insert(r);
    return r;
  }

  private void softDelete(Relationship r, Long userId, LocalDateTime now) {
    relationshipMapper.markDeleted(r.getId(), userId, now);
    r.setIsDeleted(1);
    r.setUpdatedBy(userId);
    r.setUpdatedAt(now);
  }

  /**
   * 人物软删前：解除其全部有效关系边（含配偶对向边）。
   * 调用方须已确认无子节点（产品 §3.4 v3.1.9）。
   */
  public void softDeleteAllInvolving(
      Long genealogyId, Long personId, Long userId, LocalDateTime now) {
    List<Relationship> linked =
        relationshipMapper.selectList(
            new LambdaQueryWrapper<Relationship>()
                .eq(Relationship::getGenealogyId, genealogyId)
                .eq(Relationship::getIsDeleted, 0)
                .and(
                    w ->
                        w.eq(Relationship::getFromPersonId, personId)
                            .or()
                            .eq(Relationship::getToPersonId, personId)));
    if (linked.isEmpty()) {
      return;
    }
    Set<Long> touched = new HashSet<>();
    for (Relationship r : linked) {
      if (r.getIsDeleted() != null && r.getIsDeleted() == 1) {
        continue;
      }
      softDelete(r, userId, now);
      touched.add(r.getFromPersonId());
      touched.add(r.getToPersonId());
      if ("spouse".equals(r.getRelType()) || "zhuixu".equals(r.getRelType())) {
        Relationship reverse =
            relationshipMapper.selectOne(
                new LambdaQueryWrapper<Relationship>()
                    .eq(Relationship::getGenealogyId, genealogyId)
                    .eq(Relationship::getFromPersonId, r.getToPersonId())
                    .eq(Relationship::getToPersonId, r.getFromPersonId())
                    .eq(Relationship::getRelType, r.getRelType())
                    .eq(Relationship::getIsDeleted, 0)
                    .last("LIMIT 1"));
        if (reverse != null) {
          softDelete(reverse, userId, now);
        }
      }
    }
    for (Long pid : touched) {
      if (pid != null && !pid.equals(personId)) {
        resetPersonsReview(genealogyId, pid, null);
      }
    }
    projectService.onLivePersonChanged(genealogyId);
  }

  /** @param genealogyId 非空时校验谱系，避免跨谱把别的已删边当成成功 */
  private boolean alreadyDeleted(Long relationId, Long genealogyId) {
    Relationship any = relationshipMapper.selectAnyById(relationId);
    if (any == null || any.getIsDeleted() == null || any.getIsDeleted() != 1) {
      return false;
    }
    return genealogyId == null || genealogyId.equals(any.getGenealogyId());
  }

  private void assertNotExists(Long genealogyId, Long from, Long to, String relType) {
    Long c =
        relationshipMapper.selectCount(
            new LambdaQueryWrapper<Relationship>()
                .eq(Relationship::getGenealogyId, genealogyId)
                .eq(Relationship::getFromPersonId, from)
                .eq(Relationship::getToPersonId, to)
                .eq(Relationship::getRelType, relType)
                .eq(Relationship::getIsDeleted, 0));
    if (c != null && c > 0) {
      throw new BizException(24003, "该关系已存在");
    }
  }

  private void requireActivePerson(Long genealogyId, Long personId) {
    Person p = personMapper.selectById(personId);
    if (p == null
        || !genealogyId.equals(p.getGenealogyId())
        || (p.getIsDeleted() != null && p.getIsDeleted() == 1)) {
      throw new BizException(23001, "人物不存在");
    }
  }

  private String normalizeType(String raw) {
    if (!StringUtils.hasText(raw)) {
      throw new BizException(24004, "关系类型无效");
    }
    String t = raw.trim().toLowerCase(Locale.ROOT);
    if (!ALL_TYPES.contains(t)) {
      throw new BizException(24004, "关系类型无效");
    }
    return t;
  }

  private RelationItemResponse toResponse(Relationship r) {
    return RelationItemResponse.builder()
        .id(r.getId())
        .genealogyId(r.getGenealogyId())
        .fromPersonId(r.getFromPersonId())
        .toPersonId(r.getToPersonId())
        .relType(r.getRelType())
        .remark(r.getRemark() == null ? "" : r.getRemark())
        .createdAt(DateTimes.format(r.getCreatedAt()))
        .deletedAt(r.getIsDeleted() != null && r.getIsDeleted() == 1 ? DateTimes.format(r.getUpdatedAt()) : null)
        .build();
  }

  private static String trimToNull(String s) {
    if (!StringUtils.hasText(s)) {
      return null;
    }
    return s.trim();
  }

  private Long requireUserId() {
    Long id = UserContext.getUserId();
    if (id == null) {
      throw new BizException(401, "未登录");
    }
    return id;
  }
}
