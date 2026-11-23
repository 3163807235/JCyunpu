package com.jcyunpu.project.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.jcyunpu.common.context.UserContext;
import com.jcyunpu.common.exception.BizException;
import com.jcyunpu.common.util.DateTimes;
import com.jcyunpu.genealogy.entity.Genealogy;
import com.jcyunpu.genealogy.service.GenealogyAccessService;
import com.jcyunpu.person.entity.Person;
import com.jcyunpu.person.mapper.PersonMapper;
import com.jcyunpu.project.dto.DiejiEntryResponse;
import com.jcyunpu.project.dto.LayoutTypeRequest;
import com.jcyunpu.project.dto.ResolveDoubtRequest;
import com.jcyunpu.project.dto.ReviewDoubtItemResponse;
import com.jcyunpu.project.dto.ReviewLogItemResponse;
import com.jcyunpu.project.dto.ReviewPendingItemResponse;
import com.jcyunpu.project.dto.ReviewPersonRequest;
import com.jcyunpu.project.dto.ReviewStateResponse;
import com.jcyunpu.project.entity.Project;
import com.jcyunpu.project.mapper.ProjectMapper;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 校对批注 / 终审 / 牒记预览 · 产品 §1.4 / OpenAPI §6 review/*
 */
@Service
@RequiredArgsConstructor
public class ReviewService {

  private final ProjectMapper projectMapper;
  private final PersonMapper personMapper;
  private final GenealogyAccessService accessService;
  private final ObjectMapper objectMapper;

  public List<ReviewPendingItemResponse> listPending(Long genealogyId, Long projectId) {
    requireOwner(genealogyId);
    requireProject(genealogyId, projectId);
    List<ReviewPendingItemResponse> items = new ArrayList<>();
    for (Person p : listActivePersons(genealogyId)) {
      int status = p.getReviewStatus() == null ? 0 : p.getReviewStatus();
      if (status == 0 || status == 3) {
        items.add(
            ReviewPendingItemResponse.builder()
                .id("person-" + p.getId())
                .targetType("person")
                .targetId(p.getId())
                .title(nullToEmpty(p.getNameWei()))
                .detail("第" + p.getGeneration() + "世 · " + (status == 3 ? "待整改" : "未审核"))
                .status(status)
                .build());
      }
    }
    return items;
  }

  public List<ReviewDoubtItemResponse> listDoubts(Long genealogyId, Long projectId) {
    requireOwner(genealogyId);
    requireProject(genealogyId, projectId);
    List<ReviewDoubtItemResponse> items = new ArrayList<>();
    for (Person p : listActivePersons(genealogyId)) {
      int status = p.getReviewStatus() == null ? 0 : p.getReviewStatus();
      boolean zibeiDoubt = p.getZibeiDoubt() != null && p.getZibeiDoubt() == 1;
      if (status == 2 || zibeiDoubt) {
        String note = nullToEmpty(p.getReviewNote());
        items.add(
            ReviewDoubtItemResponse.builder()
                .id(p.getId())
                .nameWei(nullToEmpty(p.getNameWei()))
                .generation(p.getGeneration())
                .reason(StringUtils.hasText(note) ? note : "字辈存疑")
                .note(note)
                .resolved(false)
                .build());
      }
    }
    return items;
  }

  public ReviewStateResponse getState(Long genealogyId, Long projectId) {
    requireOwner(genealogyId);
    Project p = requireProject(genealogyId, projectId);
    return ReviewStateResponse.builder()
        .finalPassed(Boolean.TRUE.equals(configBool(p, "finalPassed")))
        .finalPassedAt(configText(p, "finalPassedAt"))
        .logs(readLogs(p))
        .build();
  }

  @Transactional
  public void reviewPerson(
      Long genealogyId, Long projectId, Long personId, ReviewPersonRequest req) {
    requireOwner(genealogyId);
    Project project = requireProject(genealogyId, projectId);
    Person person = requirePerson(genealogyId, personId);
    String before = String.valueOf(person.getReviewStatus() == null ? 0 : person.getReviewStatus());
    int status = req.getStatus();
    String note = req.getNote() == null ? "" : req.getNote().trim();
    if ((status == 2 || status == 3) && !StringUtils.hasText(note)) {
      throw new BizException(24020, status == 2 ? "存疑必须填写原因与考证备注" : "驳回须填写整改说明");
    }
    person.setReviewStatus(status);
    person.setReviewNote(note);
    if (status == 2) {
      person.setZibeiDoubt(1);
    } else if (status == 1) {
      person.setZibeiDoubt(0);
    }
    person.setUpdatedAt(LocalDateTime.now());
    personMapper.updateById(person);

    String action =
        switch (status) {
          case 1 -> "审核通过";
          case 2 -> "标记存疑";
          case 3 -> "驳回整改";
          default -> "重置未审";
        };
    appendLog(project, action, nullToEmpty(person.getNameWei()), note, before, String.valueOf(status));
    if (Boolean.TRUE.equals(configBool(project, "finalPassed")) && status != 1) {
      putConfig(project, "finalPassed", false);
      putConfig(project, "finalPassedAt", null);
    }
    project.setUpdatedAt(LocalDateTime.now());
    projectMapper.updateById(project);
  }

  @Transactional
  public void resolveDoubt(
      Long genealogyId, Long projectId, Long personId, ResolveDoubtRequest req) {
    ReviewPersonRequest review = new ReviewPersonRequest();
    review.setStatus(Boolean.TRUE.equals(req.getPass()) ? 1 : 2);
    review.setNote(req.getNote());
    reviewPerson(genealogyId, projectId, personId, review);
  }

  @Transactional
  public ReviewStateResponse finalPass(Long genealogyId, Long projectId) {
    Genealogy g = requireOwner(genealogyId);
    if ("simple".equalsIgnoreCase(g.getMode())) {
      throw new BizException(24021, "简易模式无需终审放行");
    }
    Project project = requireProject(genealogyId, projectId);
    List<Person> persons = listActivePersons(genealogyId);
    long pending =
        persons.stream()
            .filter(
                p -> {
                  int s = p.getReviewStatus() == null ? 0 : p.getReviewStatus();
                  return s == 0 || s == 3;
                })
            .count();
    if (pending > 0) {
      throw new BizException(24013, "仍有 " + pending + " 条未审/待整改，无法终审放行");
    }
    List<Person> doubts =
        persons.stream()
            .filter(
                p -> {
                  int s = p.getReviewStatus() == null ? 0 : p.getReviewStatus();
                  return s == 2 || (p.getZibeiDoubt() != null && p.getZibeiDoubt() == 1);
                })
            .toList();
    double ratio = persons.isEmpty() ? 0 : (double) doubts.size() / persons.size();
    if (ratio > 0.05) {
      throw new BizException(
          24022,
          String.format("存疑人物占比 %.1f%% 超过 5%% 上限，请解除存疑或确认归档后重试", ratio * 100));
    }
    for (Person d : doubts) {
      if (!StringUtils.hasText(d.getReviewNote())) {
        throw new BizException(24023, "存疑人物「" + d.getNameWei() + "」缺少存疑原因与考证备注");
      }
    }
    String now = DateTimes.format(LocalDateTime.now());
    putConfig(project, "finalPassed", true);
    putConfig(project, "finalPassedAt", now);
    appendLog(project, "终审放行", "全书", "标准模式拥有者代行终审", "", "passed");
    project.setUpdatedAt(LocalDateTime.now());
    projectMapper.updateById(project);
    return getState(genealogyId, projectId);
  }

  @Transactional
  public void setLayoutType(Long genealogyId, Long projectId, LayoutTypeRequest req) {
    requireOwner(genealogyId);
    Project p = requireProject(genealogyId, projectId);
    if (p.getCurrentStage() == null || p.getCurrentStage() != 4) {
      throw new BizException(24024, "仅智能排版阶段可设置版式");
    }
    if (Boolean.TRUE.equals(configBool(p, "layoutLocked")) || p.getFinalizedAt() != null) {
      throw new BizException(24025, "版式已锁定，无法切换");
    }
    String type = req.getLayoutType() == null ? "" : req.getLayoutType().trim();
    if (!"dieji".equals(type)) {
      throw new BizException(24007, "MVP 仅开放牒记式");
    }
    p.setLayoutType(type);
    p.setUpdatedAt(LocalDateTime.now());
    projectMapper.updateById(p);
  }

  public List<DiejiEntryResponse> diejiPreview(Long genealogyId, Long projectId) {
    requireOwner(genealogyId);
    requireProject(genealogyId, projectId);
    return listActivePersons(genealogyId).stream()
        .sorted(
            Comparator.comparing((Person p) -> p.getGeneration() == null ? 0 : p.getGeneration())
                .thenComparing(Person::getId))
        .map(this::toDiejiEntry)
        .toList();
  }

  /** 批量置通过后补写审核痕迹（简易模式推进/确认纳入） */
  @Transactional
  public void appendBulkPassLog(Long genealogyId, Long projectId, String remark) {
    Project project = requireProject(genealogyId, projectId);
    appendLog(
        project,
        "批量审核通过",
        "全书",
        StringUtils.hasText(remark) ? remark : "系统批量将人物标为已通过",
        "",
        "1");
    project.setUpdatedAt(LocalDateTime.now());
    projectMapper.updateById(project);
  }

  private DiejiEntryResponse toDiejiEntry(Person p) {
    List<String> parts = new ArrayList<>();
    if (StringUtils.hasText(p.getNameZi())) {
      parts.add("字" + p.getNameZi());
    }
    if (StringUtils.hasText(p.getNameHao())) {
      parts.add("号" + p.getNameHao());
    }
    if (StringUtils.hasText(p.getZibei())) {
      parts.add("字辈" + p.getZibei());
    }
    if (StringUtils.hasText(p.getBirthDate())) {
      parts.add("生于" + p.getBirthDate());
    }
    if (StringUtils.hasText(p.getDeathDate())) {
      parts.add("卒于" + p.getDeathDate());
    }
    if (!StringUtils.hasText(p.getBirthDate()) && !StringUtils.hasText(p.getDeathDate())) {
      parts.add("生卒未详");
    }
    if (StringUtils.hasText(p.getNativePlace())) {
      parts.add("籍" + p.getNativePlace());
    }
    if (StringUtils.hasText(p.getBurialPlace())) {
      parts.add("葬" + p.getBurialPlace());
    }
    if (StringUtils.hasText(p.getBiography())) {
      String bio = p.getBiography().replaceAll("<[^>]+>", "");
      if (bio.length() > 80) {
        bio = bio.substring(0, 80);
      }
      if (StringUtils.hasText(bio)) {
        parts.add(bio);
      }
    }
    String title = nullToEmpty(p.getNameWei());
    if (StringUtils.hasText(p.getNameZi())) {
      title = title + "（" + p.getNameZi() + "）";
    }
    return DiejiEntryResponse.builder()
        .generation(p.getGeneration() == null ? 1 : p.getGeneration())
        .title(title)
        .body(String.join("，", parts) + "。")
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

  private Person requirePerson(Long genealogyId, Long personId) {
    Person p = personMapper.selectById(personId);
    if (p == null
        || !genealogyId.equals(p.getGenealogyId())
        || (p.getIsDeleted() != null && p.getIsDeleted() == 1)) {
      throw new BizException(22001, "人物不存在");
    }
    return p;
  }

  private Project requireProject(Long genealogyId, Long projectId) {
    Project p = projectMapper.selectById(projectId);
    if (p == null || !genealogyId.equals(p.getGenealogyId())) {
      throw new BizException(24000, "修谱项目不存在");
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

  private void appendLog(
      Project p, String action, String target, String remark, String before, String after) {
    ObjectNode cfg = readConfigObject(p);
    ArrayNode logs = cfg.has("reviewLogs") && cfg.get("reviewLogs").isArray()
        ? (ArrayNode) cfg.get("reviewLogs")
        : objectMapper.createArrayNode();
    ObjectNode row = objectMapper.createObjectNode();
    row.put("id", System.currentTimeMillis());
    row.put("genealogyId", p.getGenealogyId());
    row.put("action", action);
    row.put("target", target);
    row.put("remark", remark == null ? "" : remark);
    row.put("before", before == null ? "" : before);
    row.put("after", after == null ? "" : after);
    row.put("operator", "拥有者（代行）");
    row.put("createdAt", DateTimes.format(LocalDateTime.now()));
    logs.insert(0, row);
    while (logs.size() > 200) {
      logs.remove(logs.size() - 1);
    }
    cfg.set("reviewLogs", logs);
    p.setLayoutConfig(writeJson(cfg));
  }

  private List<ReviewLogItemResponse> readLogs(Project p) {
    ObjectNode cfg = readConfigObject(p);
    JsonNode n = cfg.get("reviewLogs");
    if (n == null || !n.isArray()) {
      return List.of();
    }
    List<ReviewLogItemResponse> list = new ArrayList<>();
    for (JsonNode row : n) {
      list.add(
          ReviewLogItemResponse.builder()
              .id(row.path("id").asLong())
              .genealogyId(row.path("genealogyId").asLong(p.getGenealogyId()))
              .action(row.path("action").asText(""))
              .target(row.path("target").asText(""))
              .remark(row.path("remark").asText(""))
              .before(row.path("before").asText(""))
              .after(row.path("after").asText(""))
              .operator(row.path("operator").asText("拥有者（代行）"))
              .createdAt(row.path("createdAt").asText(""))
              .build());
    }
    return list;
  }

  private ObjectNode readConfigObject(Project p) {
    try {
      if (StringUtils.hasText(p.getLayoutConfig())) {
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

  private void putConfig(Project p, String key, Object value) {
    ObjectNode cfg = readConfigObject(p);
    if (value == null) {
      cfg.putNull(key);
    } else if (value instanceof Boolean b) {
      cfg.put(key, b);
    } else {
      cfg.put(key, String.valueOf(value));
    }
    p.setLayoutConfig(writeJson(cfg));
  }

  private Boolean configBool(Project p, String key) {
    ObjectNode cfg = readConfigObject(p);
    JsonNode n = cfg.get(key);
    return n == null || n.isNull() ? null : n.asBoolean();
  }

  private String configText(Project p, String key) {
    ObjectNode cfg = readConfigObject(p);
    JsonNode n = cfg.get(key);
    return n == null || n.isNull() ? null : n.asText();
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
