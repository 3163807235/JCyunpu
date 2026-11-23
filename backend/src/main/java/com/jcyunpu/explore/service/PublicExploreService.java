package com.jcyunpu.explore.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jcyunpu.common.api.PageResult;
import com.jcyunpu.common.exception.BizException;
import com.jcyunpu.explore.dto.PublicGenealogyCardResponse;
import com.jcyunpu.explore.dto.PublicGenealogyDetailResponse;
import com.jcyunpu.genealogy.entity.Genealogy;
import com.jcyunpu.genealogy.mapper.GenealogyMapper;
import com.jcyunpu.person.entity.Person;
import com.jcyunpu.person.mapper.PersonMapper;
import com.jcyunpu.relationship.entity.Relationship;
import com.jcyunpu.relationship.mapper.RelationshipMapper;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * 寻根 · 全网公开发现（privacy_mode=3）
 * 产品 §1.8.1 / §1.8.2 / §1.8.3；OpenAPI §9.1
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PublicExploreService {

  private static final int PRIVACY_PUBLIC = 3;

  private final GenealogyMapper genealogyMapper;
  private final PersonMapper personMapper;
  private final RelationshipMapper relationshipMapper;

  public PageResult<PublicGenealogyCardResponse> list(
      long current, long size, String keyword, String surname) {
    long pageNo = Math.max(1, current);
    long pageSize = Math.min(50, Math.max(1, size));

    LambdaQueryWrapper<Genealogy> q =
        new LambdaQueryWrapper<Genealogy>()
            .eq(Genealogy::getPrivacyMode, PRIVACY_PUBLIC)
            .and(w -> w.isNull(Genealogy::getStatus).or().ne(Genealogy::getStatus, 3))
            .isNull(Genealogy::getDeletedAt)
            .orderByDesc(Genealogy::getUpdatedAt)
            .orderByDesc(Genealogy::getId);
    if (StringUtils.hasText(surname)) {
      q.like(Genealogy::getSurname, surname.trim());
    }
    if (StringUtils.hasText(keyword)) {
      String kw = keyword.trim();
      q.and(
          w ->
              w.like(Genealogy::getName, kw)
                  .or()
                  .like(Genealogy::getSurname, kw)
                  .or()
                  .like(Genealogy::getTanghao, kw)
                  .or()
                  .like(Genealogy::getShizuName, kw));
    }

    Page<Genealogy> page = genealogyMapper.selectPage(new Page<>(pageNo, pageSize), q);
    List<PublicGenealogyCardResponse> records = new ArrayList<>();
    for (Genealogy g : page.getRecords()) {
      try {
        records.add(toCard(g));
      } catch (Exception e) {
        log.warn("public explore card skip id={}: {}", g.getId(), e.toString());
      }
    }
    return new PageResult<>(page.getCurrent(), page.getSize(), page.getTotal(), records);
  }

  public PublicGenealogyDetailResponse detail(Long id) {
    Genealogy g = genealogyMapper.selectById(id);
    if (g == null
        || g.getDeletedAt() != null
        || (g.getStatus() != null && g.getStatus() == 3)
        || g.getPrivacyMode() == null
        || g.getPrivacyMode() != PRIVACY_PUBLIC) {
      throw new BizException(27001, "公开族谱不存在或未开放");
    }

    Map<String, Object> genealogy = new LinkedHashMap<>();
    genealogy.put("id", g.getId());
    genealogy.put("name", safeText(g.getName()));
    genealogy.put("surname", safeText(g.getSurname()));
    genealogy.put("hallName", safeText(g.getTanghao()));
    genealogy.put("ancestor", safeText(g.getShizuName()));
    genealogy.put("privacy", g.getPrivacyMode());

    List<Person> persons = listVisiblePersons(g.getId());
    Set<Long> visibleIds = new HashSet<>();
    List<Map<String, Object>> publicPersons = new ArrayList<>();
    for (Person p : persons) {
      visibleIds.add(p.getId());
      Map<String, Object> row = new LinkedHashMap<>();
      row.put("id", p.getId());
      row.put("personNo", safeText(p.getPersonNo()));
      row.put("generation", p.getGeneration() == null ? 1 : p.getGeneration());
      row.put("nameWei", safeText(p.getNameWei()));
      row.put("gender", p.getGender() == null ? 0 : p.getGender());
      row.put("xingdi", safeText(p.getXingdi()));
      boolean alive = p.getIsAlive() != null && p.getIsAlive() == 1;
      row.put("birthDate", desensitizeBirth(safeText(p.getBirthDate()), alive));
      row.put("deathDate", alive ? null : safeText(p.getDeathDate()));
      row.put("isAlive", alive ? 1 : 0);
      row.put("zibei", safeText(p.getZibei()));
      publicPersons.add(row);
    }

    List<Map<String, Object>> publicRelations = new ArrayList<>();
    if (!visibleIds.isEmpty()) {
      List<Relationship> rels =
          relationshipMapper.selectList(
              new LambdaQueryWrapper<Relationship>()
                  .eq(Relationship::getGenealogyId, g.getId())
                  .eq(Relationship::getIsDeleted, 0)
                  .in(
                      Relationship::getRelType,
                      List.of(
                          "father",
                          "sifu",
                          "jiantiao",
                          "jifu",
                          "yifu",
                          "mother",
                          "spouse",
                          "zhuixu")));
      for (Relationship r : rels) {
        if (!visibleIds.contains(r.getFromPersonId()) || !visibleIds.contains(r.getToPersonId())) {
          continue;
        }
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", r.getId());
        row.put("fromPersonId", r.getFromPersonId());
        row.put("toPersonId", r.getToPersonId());
        row.put("relType", r.getRelType());
        publicRelations.add(row);
      }
    }

    return PublicGenealogyDetailResponse.builder()
        .genealogy(genealogy)
        .persons(publicPersons)
        .relations(publicRelations)
        .readonly(true)
        .build();
  }

  private PublicGenealogyCardResponse toCard(Genealogy g) {
    long count = listVisiblePersons(g.getId()).size();
    return PublicGenealogyCardResponse.builder()
        .id(g.getId())
        .name(safeText(g.getName()))
        .surname(safeText(g.getSurname()))
        .hallName(safeText(g.getTanghao()))
        .ancestor(safeText(g.getShizuName()))
        .publicPersonCount((int) Math.min(count, Integer.MAX_VALUE))
        .build();
  }

  /**
   * MVP：人物可见只跟族谱 privacy_mode + 软删；不按 person.privacy_level 过滤（§1.8.3）。
   */
  private List<Person> listVisiblePersons(Long genealogyId) {
    return personMapper.selectList(
        new LambdaQueryWrapper<Person>()
            .eq(Person::getGenealogyId, genealogyId)
            .orderByAsc(Person::getGeneration)
            .orderByAsc(Person::getId));
  }

  /** 访客强制最严格脱敏 · §1.8.2 */
  private static String desensitizeBirth(String birthDate, boolean alive) {
    if (birthDate == null || !alive) {
      return birthDate;
    }
    return "生卒已脱敏";
  }

  private static String safeText(String raw) {
    if (raw == null) {
      return null;
    }
    String cleaned = raw.replace("\u0000", "").trim();
    return cleaned.isEmpty() ? null : cleaned;
  }
}
