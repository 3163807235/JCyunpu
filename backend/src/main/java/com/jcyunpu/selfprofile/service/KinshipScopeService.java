package com.jcyunpu.selfprofile.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.jcyunpu.common.exception.BizException;
import com.jcyunpu.genealogy.entity.Genealogy;
import com.jcyunpu.genealogy.service.GenealogyAccessService;
import com.jcyunpu.relationship.entity.Relationship;
import com.jcyunpu.relationship.mapper.RelationshipMapper;
import com.jcyunpu.selfprofile.entity.PersonBinding;
import com.jcyunpu.selfprofile.mapper.PersonBindingMapper;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 族谱成员可见范围（认领专题 §3.1）：上一代父母、本代自己与兄弟姊妹、
 * 下一代为自己与兄弟姊妹的全体子女（含侄甥）。拥有者与采编返回 null，表示不限制。
 */
@Service
@RequiredArgsConstructor
public class KinshipScopeService {

  private static final Set<String> PARENT_TYPES =
      Set.of("father", "sifu", "jiantiao", "jifu", "yifu", "mother");

  private final GenealogyAccessService accessService;
  private final PersonBindingMapper bindingMapper;
  private final RelationshipMapper relationshipMapper;

  /** @return null 表示不限制；空集表示成员尚未认领 */
  public Set<Long> memberWindow(Genealogy genealogy, Long userId) {
    String membership = accessService.resolveMembership(genealogy, userId);
    if (!GenealogyAccessService.MEMBER.equals(membership)) {
      return null;
    }
    PersonBinding binding =
        bindingMapper.selectOne(
            new LambdaQueryWrapper<PersonBinding>()
                .eq(PersonBinding::getGenealogyId, genealogy.getId())
                .eq(PersonBinding::getUserId, userId)
                .last("LIMIT 1"));
    if (binding == null || binding.getPersonId() == null) {
      return Set.of();
    }
    return windowOf(genealogy.getId(), binding.getPersonId());
  }

  public void assertVisible(Genealogy genealogy, Long userId, Long personId) {
    Set<Long> window = memberWindow(genealogy, userId);
    if (window == null) {
      return;
    }
    if (!window.contains(personId)) {
      throw new BizException(26110, "只能查看父母、自己和兄弟姊妹及其子女");
    }
  }

  /**
   * 三辈窗口：父母 → 自己与共父/共母兄弟姊妹 → 该辈全体子女。
   * 不含配偶、祖辈、孙辈及其他房支。
   */
  private Set<Long> windowOf(Long genealogyId, Long selfId) {
    List<Relationship> rels =
        relationshipMapper.selectList(
            new LambdaQueryWrapper<Relationship>()
                .eq(Relationship::getGenealogyId, genealogyId)
                .eq(Relationship::getIsDeleted, 0)
                .in(Relationship::getRelType, PARENT_TYPES));

    Set<Long> ids = new HashSet<>();
    ids.add(selfId);

    Set<Long> parentIds = new HashSet<>();
    for (Relationship rel : rels) {
      if (rel.getRelType() == null) {
        continue;
      }
      if (selfId.equals(rel.getFromPersonId())) {
        ids.add(rel.getToPersonId());
        parentIds.add(rel.getToPersonId());
      }
    }

    // 本代：自己 + 共父母的兄弟姊妹
    Set<Long> siblingGen = new HashSet<>();
    siblingGen.add(selfId);
    if (!parentIds.isEmpty()) {
      for (Relationship rel : rels) {
        if (rel.getRelType() == null || !parentIds.contains(rel.getToPersonId())) {
          continue;
        }
        siblingGen.add(rel.getFromPersonId());
      }
    }
    ids.addAll(siblingGen);

    // 下一代：本代每个人的子女（含本人子女与侄甥）
    for (Relationship rel : rels) {
      if (rel.getRelType() == null || !siblingGen.contains(rel.getToPersonId())) {
        continue;
      }
      ids.add(rel.getFromPersonId());
    }
    return ids;
  }
}
