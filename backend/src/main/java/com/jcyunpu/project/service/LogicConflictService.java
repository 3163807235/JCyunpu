package com.jcyunpu.project.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.jcyunpu.common.context.UserContext;
import com.jcyunpu.common.exception.BizException;
import com.jcyunpu.genealogy.entity.Genealogy;
import com.jcyunpu.genealogy.service.GenealogyAccessService;
import com.jcyunpu.person.entity.Person;
import com.jcyunpu.person.mapper.PersonMapper;
import com.jcyunpu.project.dto.LogicConflictItemResponse;
import com.jcyunpu.project.dto.LogicConflictListResponse;
import com.jcyunpu.project.dto.LogicConflictStatusRequest;
import com.jcyunpu.project.entity.Project;
import com.jcyunpu.project.mapper.ProjectMapper;
import com.jcyunpu.relationship.entity.Relationship;
import com.jcyunpu.relationship.mapper.RelationshipMapper;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 校对「逻辑冲突检测」MVP 基础版 · 产品 v3.1.6 §1.4
 *
 * <p>同步全量计算，不落库冲突本体；确认/存疑状态写入活跃项目 layout_config.logicConflictStates。
 * 基础版仅标黄提醒，不拦截终审（blocksFinalPass=false）。
 */
@Service
@RequiredArgsConstructor
public class LogicConflictService {

  private static final Set<String> FATHER_TYPES =
      Set.of("father", "sifu", "jiantiao", "jifu", "yifu");
  private static final Set<String> PARENT_TYPES =
      Set.of("father", "sifu", "jiantiao", "jifu", "yifu", "mother");
  private static final Set<String> SPOUSE_TYPES = Set.of("spouse", "zhuixu");
  private static final Set<String> STATUS_SET = Set.of("open", "acked", "doubt");
  private static final Pattern YEAR_PATTERN = Pattern.compile("(1[0-9]{3}|20[0-9]{2})");

  private final PersonMapper personMapper;
  private final RelationshipMapper relationshipMapper;
  private final ProjectMapper projectMapper;
  private final GenealogyAccessService accessService;
  private final ObjectMapper objectMapper;

  public LogicConflictListResponse list(Long genealogyId) {
    Genealogy g = requireOwner(genealogyId);
    List<Person> persons = listActivePersons(genealogyId);
    List<Relationship> relations = listActiveRelations(genealogyId);
    Map<Long, Person> byId = new HashMap<>();
    for (Person p : persons) {
      byId.put(p.getId(), p);
    }

    List<LogicConflictItemResponse> detected = new ArrayList<>();
    detected.addAll(detectEraConflicts(persons, relations, byId));
    detected.addAll(detectGapConflicts(persons, relations, byId));
    detected.addAll(detectDuplicates(persons));
    detected.addAll(detectRelationAnomalies(relations, byId));
    detected.addAll(detectZibeiMismatches(g, persons));

    Map<String, String> states = readStates(findActiveProject(genealogyId));
    List<LogicConflictItemResponse> items = new ArrayList<>();
    for (LogicConflictItemResponse row : detected) {
      String status = states.getOrDefault(row.getKey(), "open");
      if (!STATUS_SET.contains(status)) {
        status = "open";
      }
      items.add(
          LogicConflictItemResponse.builder()
              .key(row.getKey())
              .dimension(row.getDimension())
              .title(row.getTitle())
              .detail(row.getDetail())
              .status(status)
              .personIds(row.getPersonIds())
              .build());
    }

    items.sort(
        Comparator.comparing(LogicConflictItemResponse::getDimension)
            .thenComparing(LogicConflictItemResponse::getKey));

    int open = 0;
    int acked = 0;
    int doubt = 0;
    for (LogicConflictItemResponse item : items) {
      switch (item.getStatus()) {
        case "acked" -> acked++;
        case "doubt" -> doubt++;
        default -> open++;
      }
    }

    return LogicConflictListResponse.builder()
        .genealogyId(genealogyId)
        .total(items.size())
        .openCount(open)
        .ackedCount(acked)
        .doubtCount(doubt)
        .blocksFinalPass(false)
        .items(items)
        .build();
  }

  @Transactional
  public LogicConflictItemResponse updateStatus(
      Long genealogyId, String conflictKey, LogicConflictStatusRequest req) {
    requireOwner(genealogyId);
    if (!StringUtils.hasText(conflictKey)) {
      throw new BizException(24030, "冲突键无效");
    }
    String status = req.getStatus() == null ? "" : req.getStatus().trim();
    if (!STATUS_SET.contains(status)) {
      throw new BizException(24031, "状态仅支持 open / acked / doubt");
    }

    LogicConflictListResponse current = list(genealogyId);
    LogicConflictItemResponse target =
        current.getItems().stream()
            .filter(i -> conflictKey.equals(i.getKey()))
            .findFirst()
            .orElseThrow(() -> new BizException(24032, "未找到该冲突条目（可能数据已变更）"));

    Project project = requireActiveProject(genealogyId);
    ObjectNode cfg = readConfigObject(project);
    ObjectNode states =
        cfg.has("logicConflictStates") && cfg.get("logicConflictStates").isObject()
            ? (ObjectNode) cfg.get("logicConflictStates")
            : objectMapper.createObjectNode();
    if ("open".equals(status)) {
      states.remove(conflictKey);
    } else {
      states.put(conflictKey, status);
    }
    cfg.set("logicConflictStates", states);
    project.setLayoutConfig(writeJson(cfg));
    project.setUpdatedAt(LocalDateTime.now());
    projectMapper.updateById(project);

    return LogicConflictItemResponse.builder()
        .key(target.getKey())
        .dimension(target.getDimension())
        .title(target.getTitle())
        .detail(target.getDetail())
        .status(status)
        .personIds(target.getPersonIds())
        .build();
  }

  // —— 五维检测 ——

  /** 年代冲突：父出生不早于子女；本人卒年早于生年 */
  private List<LogicConflictItemResponse> detectEraConflicts(
      List<Person> persons, List<Relationship> relations, Map<Long, Person> byId) {
    List<LogicConflictItemResponse> out = new ArrayList<>();
    for (Person p : persons) {
      Integer birth = extractYear(p.getBirthDate());
      Integer death = extractYear(p.getDeathDate());
      if (birth != null && death != null && death < birth) {
        out.add(
            item(
                "era",
                "era-lifespan-" + p.getId(),
                "生卒年矛盾",
                displayName(p) + "：卒年（" + death + "）早于生年（" + birth + "）",
                List.of(p.getId())));
      }
    }
    for (Relationship r : relations) {
      if (!FATHER_TYPES.contains(nullToEmpty(r.getRelType()))) {
        continue;
      }
      Person child = byId.get(r.getFromPersonId());
      Person father = byId.get(r.getToPersonId());
      if (child == null || father == null) {
        continue;
      }
      Integer childBirth = extractYear(child.getBirthDate());
      Integer fatherBirth = extractYear(father.getBirthDate());
      if (childBirth == null || fatherBirth == null) {
        continue;
      }
      if (fatherBirth >= childBirth) {
        out.add(
            item(
                "era",
                "era-father-age-" + child.getId() + "-" + father.getId(),
                "父龄与子女矛盾",
                displayName(father)
                    + "（生 "
                    + fatherBirth
                    + "）不早于子女 "
                    + displayName(child)
                    + "（生 "
                    + childBirth
                    + "）",
                List.of(father.getId(), child.getId())));
      }
    }
    return out;
  }

  /** 断代缺失：世代跳跃；非一世人物缺父系 */
  private List<LogicConflictItemResponse> detectGapConflicts(
      List<Person> persons, List<Relationship> relations, Map<Long, Person> byId) {
    List<LogicConflictItemResponse> out = new ArrayList<>();
    Set<Long> hasFather = new HashSet<>();
    for (Relationship r : relations) {
      if (!FATHER_TYPES.contains(nullToEmpty(r.getRelType()))) {
        continue;
      }
      hasFather.add(r.getFromPersonId());
      Person child = byId.get(r.getFromPersonId());
      Person father = byId.get(r.getToPersonId());
      if (child == null || father == null) {
        continue;
      }
      int cg = gen(child);
      int fg = gen(father);
      if (cg > 0 && fg > 0 && cg != fg + 1) {
        out.add(
            item(
                "gap",
                "gap-jump-" + child.getId() + "-" + father.getId(),
                "世代跳跃",
                displayName(father)
                    + "（第"
                    + fg
                    + "世）与子女 "
                    + displayName(child)
                    + "（第"
                    + cg
                    + "世）相差 "
                    + Math.abs(cg - fg)
                    + " 世",
                List.of(father.getId(), child.getId())));
      }
    }
    for (Person p : persons) {
      int g = gen(p);
      if (g > 1 && !hasFather.contains(p.getId())) {
        out.add(
            item(
                "gap",
                "gap-nofather-" + p.getId(),
                "关键人物无父关系",
                displayName(p) + "（第" + g + "世）未绑定生父/嗣父等父系关系",
                List.of(p.getId())));
      }
    }
    return out;
  }

  /** 重复人物：姓名+世代相同，且生年接近或均缺 */
  private List<LogicConflictItemResponse> detectDuplicates(List<Person> persons) {
    List<LogicConflictItemResponse> out = new ArrayList<>();
    Map<String, List<Person>> groups = new LinkedHashMap<>();
    for (Person p : persons) {
      String name = nullToEmpty(p.getNameWei()).trim();
      if (!StringUtils.hasText(name)) {
        continue;
      }
      String key = name + "#" + gen(p);
      groups.computeIfAbsent(key, k -> new ArrayList<>()).add(p);
    }
    for (List<Person> group : groups.values()) {
      if (group.size() < 2) {
        continue;
      }
      for (int i = 0; i < group.size(); i++) {
        for (int j = i + 1; j < group.size(); j++) {
          Person a = group.get(i);
          Person b = group.get(j);
          if (!similarLife(a, b)) {
            continue;
          }
          long idLo = Math.min(a.getId(), b.getId());
          long idHi = Math.max(a.getId(), b.getId());
          out.add(
              item(
                  "duplicate",
                  "dup-" + idLo + "-" + idHi,
                  "疑似重复人物",
                  displayName(a)
                      + " 与 "
                      + displayName(b)
                      + "：同名同世代"
                      + lifeHint(a, b),
                  List.of(a.getId(), b.getId())));
        }
      }
    }
    return out;
  }

  /** 关系异常：父性别为女；多人同为父系；配偶为直系血亲 */
  private List<LogicConflictItemResponse> detectRelationAnomalies(
      List<Relationship> relations, Map<Long, Person> byId) {
    List<LogicConflictItemResponse> out = new ArrayList<>();
    Map<Long, List<Relationship>> fathersByChild = new HashMap<>();
    for (Relationship r : relations) {
      String type = nullToEmpty(r.getRelType());
      if (FATHER_TYPES.contains(type)) {
        fathersByChild.computeIfAbsent(r.getFromPersonId(), k -> new ArrayList<>()).add(r);
        Person father = byId.get(r.getToPersonId());
        if (father != null && father.getGender() != null && father.getGender() == 2) {
          Person child = byId.get(r.getFromPersonId());
          out.add(
              item(
                  "relation",
                  "rel-father-gender-" + r.getId(),
                  "性别与关系冲突",
                  displayName(father)
                      + " 性别为女，却作为 "
                      + (child == null ? "某人" : displayName(child))
                      + " 的父系（"
                      + type
                      + "）",
                  child == null
                      ? List.of(father.getId())
                      : List.of(father.getId(), child.getId())));
        }
      }
      if ("mother".equals(type)) {
        Person mother = byId.get(r.getToPersonId());
        Person child = byId.get(r.getFromPersonId());
        if (mother != null && mother.getGender() != null && mother.getGender() == 1) {
          out.add(
              item(
                  "relation",
                  "rel-mother-gender-" + r.getId(),
                  "性别与关系冲突",
                  displayName(mother)
                      + " 性别为男，却作为 "
                      + (child == null ? "某人" : displayName(child))
                      + " 的生母",
                  child == null
                      ? List.of(mother.getId())
                      : List.of(mother.getId(), child.getId())));
        }
      }
    }

    for (Map.Entry<Long, List<Relationship>> e : fathersByChild.entrySet()) {
      if (e.getValue().size() < 2) {
        continue;
      }
      Person child = byId.get(e.getKey());
      if (child == null) {
        continue;
      }
      List<String> names = new ArrayList<>();
      List<Long> ids = new ArrayList<>();
      ids.add(child.getId());
      for (Relationship r : e.getValue()) {
        Person f = byId.get(r.getToPersonId());
        if (f != null) {
          names.add(displayName(f) + "(" + r.getRelType() + ")");
          ids.add(f.getId());
        }
      }
      out.add(
          item(
              "relation",
              "rel-multi-father-" + child.getId(),
              "多人同时为父系",
              displayName(child) + " 同时挂有 " + e.getValue().size() + " 条父系：" + String.join("、", names),
              ids));
    }

    Set<String> seenSpousePairs = new HashSet<>();
    for (Relationship r : relations) {
      if (!SPOUSE_TYPES.contains(nullToEmpty(r.getRelType()))) {
        continue;
      }
      Long a = r.getFromPersonId();
      Long b = r.getToPersonId();
      if (a == null || b == null) {
        continue;
      }
      String pairKey = Math.min(a, b) + "-" + Math.max(a, b);
      if (!seenSpousePairs.add(pairKey)) {
        continue;
      }
      if (isDirectBloodKin(a, b, relations)) {
        Person pa = byId.get(a);
        Person pb = byId.get(b);
        out.add(
            item(
                "relation",
                "rel-spouse-blood-" + pairKey,
                "配偶为直系血亲",
                (pa == null ? "人物" + a : displayName(pa))
                    + " 与 "
                    + (pb == null ? "人物" + b : displayName(pb))
                    + " 存在配偶关系，且互为父母/子女",
                List.of(a, b)));
      }
    }
    return out;
  }

  /** 字辈不匹配：有派语时，人物字辈与对应世代不符 */
  private List<LogicConflictItemResponse> detectZibeiMismatches(Genealogy g, List<Person> persons) {
    List<LogicConflictItemResponse> out = new ArrayList<>();
    String poem = g.getZibeiPoem() == null ? "" : g.getZibeiPoem().replaceAll("\\s+", "");
    if (!StringUtils.hasText(poem)) {
      return out;
    }
    int start = g.getZibeiStartGen() == null ? 1 : g.getZibeiStartGen();
    for (Person p : persons) {
      String zibei = nullToEmpty(p.getZibei()).trim();
      if (!StringUtils.hasText(zibei)) {
        continue;
      }
      int generation = gen(p);
      int idx = generation - start;
      if (idx < 0 || idx >= poem.length()) {
        out.add(
            item(
                "zibei",
                "zibei-oor-" + p.getId(),
                "字辈世代超出派语",
                displayName(p)
                    + "（第"
                    + generation
                    + "世）字辈「"
                    + zibei
                    + "」超出字辈诗范围（起始第"
                    + start
                    + "世，共 "
                    + poem.length()
                    + " 字）",
                List.of(p.getId())));
        continue;
      }
      String expected = String.valueOf(poem.charAt(idx));
      if (!Objects.equals(expected, zibei)) {
        out.add(
            item(
                "zibei",
                "zibei-mismatch-" + p.getId(),
                "字辈与派语不匹配",
                displayName(p)
                    + "（第"
                    + generation
                    + "世）字辈「"
                    + zibei
                    + "」，派语对应「"
                    + expected
                    + "」",
                List.of(p.getId())));
      }
    }
    return out;
  }

  // —— helpers ——

  private boolean isDirectBloodKin(Long a, Long b, List<Relationship> relations) {
    for (Relationship r : relations) {
      if (!PARENT_TYPES.contains(nullToEmpty(r.getRelType()))) {
        continue;
      }
      if ((Objects.equals(r.getFromPersonId(), a) && Objects.equals(r.getToPersonId(), b))
          || (Objects.equals(r.getFromPersonId(), b) && Objects.equals(r.getToPersonId(), a))) {
        return true;
      }
    }
    return false;
  }

  private boolean similarLife(Person a, Person b) {
    Integer ya = extractYear(a.getBirthDate());
    Integer yb = extractYear(b.getBirthDate());
    if (ya == null && yb == null) {
      return true;
    }
    if (ya == null || yb == null) {
      return true;
    }
    return Math.abs(ya - yb) <= 2;
  }

  private String lifeHint(Person a, Person b) {
    Integer ya = extractYear(a.getBirthDate());
    Integer yb = extractYear(b.getBirthDate());
    if (ya == null && yb == null) {
      return "（生年均缺）";
    }
    if (ya != null && yb != null) {
      return "（生年 " + ya + " / " + yb + "）";
    }
    return "（一方生年缺失）";
  }

  private static Integer extractYear(String raw) {
    if (!StringUtils.hasText(raw)) {
      return null;
    }
    String text = raw.trim();
    int sep = text.indexOf('｜');
    if (sep > 0) {
      text = text.substring(0, sep);
    }
    Matcher m = YEAR_PATTERN.matcher(text);
    if (m.find()) {
      return Integer.parseInt(m.group(1));
    }
    return null;
  }

  private static int gen(Person p) {
    return p.getGeneration() == null ? 0 : p.getGeneration();
  }

  private static String displayName(Person p) {
    String name = nullToEmpty(p.getNameWei()).trim();
    return StringUtils.hasText(name) ? name : ("人物#" + p.getId());
  }

  private static LogicConflictItemResponse item(
      String dimension, String key, String title, String detail, List<Long> personIds) {
    return LogicConflictItemResponse.builder()
        .key(key)
        .dimension(dimension)
        .title(title)
        .detail(detail)
        .status("open")
        .personIds(personIds)
        .build();
  }

  private List<Person> listActivePersons(Long genealogyId) {
    return personMapper.selectList(
        new LambdaQueryWrapper<Person>()
            .eq(Person::getGenealogyId, genealogyId)
            .eq(Person::getIsDeleted, 0)
            .orderByAsc(Person::getGeneration)
            .orderByAsc(Person::getId));
  }

  private List<Relationship> listActiveRelations(Long genealogyId) {
    return relationshipMapper.selectList(
        new LambdaQueryWrapper<Relationship>()
            .eq(Relationship::getGenealogyId, genealogyId)
            .eq(Relationship::getIsDeleted, 0));
  }

  private Map<String, String> readStates(Project project) {
    Map<String, String> map = new HashMap<>();
    if (project == null) {
      return map;
    }
    ObjectNode cfg = readConfigObject(project);
    JsonNode n = cfg.get("logicConflictStates");
    if (n == null || !n.isObject()) {
      return map;
    }
    n.fields()
        .forEachRemaining(
            e -> {
              if (e.getValue() != null && e.getValue().isTextual()) {
                map.put(e.getKey(), e.getValue().asText());
              }
            });
    return map;
  }

  private Project findActiveProject(Long genealogyId) {
    return projectMapper.selectOne(
        new LambdaQueryWrapper<Project>()
            .eq(Project::getGenealogyId, genealogyId)
            .isNull(Project::getArchivedAt)
            .orderByDesc(Project::getId)
            .last("LIMIT 1"));
  }

  private Project requireActiveProject(Long genealogyId) {
    Project p = findActiveProject(genealogyId);
    if (p == null) {
      throw new BizException(24000, "请先创建修谱项目后再标记冲突状态");
    }
    return p;
  }

  private Genealogy requireOwner(Long genealogyId) {
    Long userId = UserContext.getUserId();
    if (userId == null) {
      throw new BizException(401, "未登录");
    }
    return accessService.requireOwned(genealogyId, userId);
  }

  private ObjectNode readConfigObject(Project p) {
    try {
      if (p != null && StringUtils.hasText(p.getLayoutConfig())) {
        JsonNode n = objectMapper.readTree(p.getLayoutConfig());
        if (n != null && n.isObject()) {
          return (ObjectNode) n;
        }
      }
    } catch (Exception ignored) {
      // fallthrough
    }
    return objectMapper.createObjectNode();
  }

  private String writeJson(Object value) {
    try {
      return objectMapper.writeValueAsString(value);
    } catch (Exception e) {
      throw new BizException(500, "项目数据序列化失败");
    }
  }

  private static String nullToEmpty(String s) {
    return s == null ? "" : s;
  }
}
