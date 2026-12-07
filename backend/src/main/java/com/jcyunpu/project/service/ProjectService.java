package com.jcyunpu.project.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.jcyunpu.archive.entity.VersionSnapshot;
import com.jcyunpu.archive.mapper.VersionSnapshotMapper;
import com.jcyunpu.chapter.service.ChapterService;
import com.jcyunpu.common.context.UserContext;
import com.jcyunpu.common.exception.BizException;
import com.jcyunpu.common.util.DateTimes;
import com.jcyunpu.genealogy.entity.Genealogy;
import com.jcyunpu.genealogy.service.GenealogyAccessService;
import com.jcyunpu.person.entity.Person;
import com.jcyunpu.person.mapper.PersonMapper;
import com.jcyunpu.project.dto.LayoutVolumeConfigRequest;
import com.jcyunpu.project.dto.LayoutVolumeConfigResponse;
import com.jcyunpu.project.dto.VolumeRegisterConfig;
import com.jcyunpu.project.dto.VolumeTreeConfig;
import com.jcyunpu.project.dto.ProjectEditorSeat;
import com.jcyunpu.project.dto.ProjectInfoResponse;
import com.jcyunpu.project.dto.ProjectItemResponse;
import com.jcyunpu.project.dto.ProjectSaveRequest;
import com.jcyunpu.project.entity.Project;
import com.jcyunpu.project.mapper.ProjectMapper;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 修谱项目与五步流程门禁 · 产品 §0.6 / §1.4 / OpenAPI §6
 */
@Service
@RequiredArgsConstructor
public class ProjectService {

  private final ProjectMapper projectMapper;
  private final VersionSnapshotMapper snapshotMapper;
  private final PersonMapper personMapper;
  private final GenealogyAccessService accessService;
  private final ChapterService chapterService;
  private final ReviewService reviewService;
  private final ObjectMapper objectMapper;

  public List<ProjectItemResponse> list(Long genealogyId) {
    Long userId = requireUserId();
    accessService.requireAccess(accessService.requireActive(genealogyId), userId);
    return projectMapper
        .selectList(
            new LambdaQueryWrapper<Project>()
                .eq(Project::getGenealogyId, genealogyId)
                .orderByDesc(Project::getBatchNo)
                .orderByDesc(Project::getId))
        .stream()
        .map(this::toItem)
        .toList();
  }

  public ProjectItemResponse get(Long genealogyId, Long projectId) {
    Long userId = requireUserId();
    accessService.requireAccess(accessService.requireActive(genealogyId), userId);
    return toItem(requireProject(genealogyId, projectId));
  }

  /** 当前活跃项目（未归档）；无则返回未初始化草稿 */
  public ProjectInfoResponse getActiveInfo(Long genealogyId) {
    Long userId = requireUserId();
    accessService.requireAccess(accessService.requireActive(genealogyId), userId);
    Project p = findActive(genealogyId);
    if (p == null) {
      return emptyDraft();
    }
    return toInfo(p);
  }

  public boolean isInitialized(Long genealogyId) {
    Long userId = requireUserId();
    accessService.requireAccess(accessService.requireActive(genealogyId), userId);
    Project p = findActive(genealogyId);
    return p != null && isInitialized(p);
  }

  @Transactional
  public ProjectInfoResponse saveActive(Long genealogyId, ProjectSaveRequest req) {
    Long userId = requireUserId();
    Genealogy g = accessService.requireActiveWritable(genealogyId, userId);
    if (GenealogyAccessService.MEMBER.equals(
        accessService.resolveMembership(g, userId))) {
      throw new BizException(21004, "成员只读，无法保存修谱项目");
    }
    // MVP：仅拥有者可创建/改项目配置
    if (!userId.equals(g.getOwnerUserId())) {
      throw new BizException(21003, "仅族谱拥有者可配置修谱项目");
    }

    Project p = findActive(genealogyId);
    LocalDateTime now = LocalDateTime.now();
    if (p == null) {
      p = new Project();
      p.setGenealogyId(genealogyId);
      p.setProjectType(req.getProjectType() == null ? 1 : req.getProjectType());
      p.setBatchNo(nextBatchNo(genealogyId));
      p.setCurrentStage(1);
      p.setLayoutDirty(0);
      p.setLayoutType("dieji");
      p.setCreatedBy(userId);
      p.setCreatedAt(now);
    }

    applySave(p, req);
    p.setUpdatedAt(now);
    if (p.getId() == null) {
      projectMapper.insert(p);
    } else {
      projectMapper.updateById(p);
    }
    chapterService.upsertFanli(genealogyId, p.getId(), p.getFanli(), userId);
    return toInfo(p);
  }

  @Transactional
  public ProjectItemResponse create(Long genealogyId, ProjectSaveRequest req) {
    return toItem(requireProject(genealogyId, saveActive(genealogyId, req).getId()));
  }

  @Transactional
  public ProjectItemResponse update(Long genealogyId, Long projectId, ProjectSaveRequest req) {
    Long userId = requireUserId();
    accessService.requireOwned(genealogyId, userId);
    Project p = requireProject(genealogyId, projectId);
    if (p.getArchivedAt() != null) {
      throw new BizException(24010, "已归档项目不可修改");
    }
    applySave(p, req);
    p.setUpdatedAt(LocalDateTime.now());
    projectMapper.updateById(p);
    chapterService.upsertFanli(genealogyId, p.getId(), p.getFanli(), userId);
    return toItem(p);
  }

  /**
   * 前端兼容：直接设目标阶段（仅允许相邻一步，含简易 2↔4）
   */
  @Transactional
  public ProjectItemResponse updateStage(Long genealogyId, int targetStage) {
    Long userId = requireUserId();
    Genealogy g = accessService.requireOwned(genealogyId, userId);
    Project p = requireStageProject(genealogyId);
    int from = p.getCurrentStage() == null ? 1 : p.getCurrentStage();
    if (from == targetStage) {
      return toItem(p);
    }
    Integer expectedNext = nextStage(g.getMode(), from);
    Integer expectedPrev = prevStage(g.getMode(), from);
    if (Objects.equals(targetStage, expectedNext)) {
      return advance(genealogyId, p.getId());
    }
    if (Objects.equals(targetStage, expectedPrev)) {
      return rollback(genealogyId, p.getId());
    }
    throw new BizException(24001, "禁止越级推进或回退，请按相邻阶段操作");
  }

  @Transactional
  public ProjectItemResponse advance(Long genealogyId, Long projectId) {
    Long userId = requireUserId();
    Genealogy g = accessService.requireOwned(genealogyId, userId);
    Project p = requireProject(genealogyId, projectId);
    if (p.getArchivedAt() != null) {
      throw new BizException(24010, "已归档项目不可推进");
    }
    int from = p.getCurrentStage() == null ? 1 : p.getCurrentStage();
    Integer to = nextStage(g.getMode(), from);
    if (to == null) {
      throw new BizException(24002, "已到归档阶段，不可再推进");
    }
    assertCanAdvance(g, p, from, to);
    applyAdvance(g, p, from, to);
    return toItem(p);
  }

  @Transactional
  public ProjectItemResponse rollback(Long genealogyId, Long projectId) {
    Long userId = requireUserId();
    accessService.requireOwned(genealogyId, userId);
    Project p = requireProject(genealogyId, projectId);
    if (hasPublishedSnapshot(p.getId())) {
      throw new BizException(24003, "发布归档后不可回退，请新建续修");
    }
    int from = p.getCurrentStage() == null ? 1 : p.getCurrentStage();
    Integer to = prevStage(accessService.requireActive(genealogyId).getMode(), from);
    if (to == null) {
      throw new BizException(24004, "已是首个阶段");
    }
    applyRollback(p, from, to);
    return toItem(p);
  }

  @Transactional
  public ProjectItemResponse lockLayout(Long genealogyId, Long projectId) {
    Long userId = requireUserId();
    accessService.requireOwned(genealogyId, userId);
    Project p = requireProject(genealogyId, projectId);
    if (p.getCurrentStage() == null || p.getCurrentStage() != 4) {
      throw new BizException(24005, "仅智能排版阶段可锁定版式");
    }
    if (p.getLayoutDirty() != null && p.getLayoutDirty() == 1) {
      throw new BizException(24006, "活数据已变更，请先确认后再锁定版式");
    }
    if (!StringUtils.hasText(p.getLayoutType())) {
      p.setLayoutType("dieji");
    }
    if (!"dieji".equals(p.getLayoutType())) {
      throw new BizException(24007, "MVP 仅开放牒记式");
    }
    p.setFinalizedAt(LocalDateTime.now());
    p.setUpdatedAt(LocalDateTime.now());
    putConfig(p, "layoutLocked", true);
    projectMapper.updateById(p);
    return toItem(p);
  }

  /**
   * 发布归档：若尚未 archived，校验 4→5 门禁并落档；已归档则原样返回供写快照。
   * OpenAPI §9 archive
   */
  @Transactional
  public Project archiveForPublish(Long genealogyId, Long projectId) {
    Long userId = requireUserId();
    Genealogy g = accessService.requireOwned(genealogyId, userId);
    Project p = requireProject(genealogyId, projectId);
    if (p.getArchivedAt() != null && hasPublishedSnapshot(p.getId())) {
      return p;
    }
    int from = p.getCurrentStage() == null ? 1 : p.getCurrentStage();
    if (from == 4) {
      assertCanAdvance(g, p, 4, 5);
      applyAdvance(g, p, 4, 5);
    } else if (from != 5) {
      throw new BizException(24015, "请先推进至智能排版并锁定版式后再归档");
    } else {
      assertCanAdvance(g, p, 4, 5);
    }
    LocalDateTime now = LocalDateTime.now();
    p.setArchivedAt(now);
    p.setCurrentStage(5);
    p.setUpdatedAt(now);
    projectMapper.updateById(p);
    return p;
  }

  /** 简易模式：排版期活数据变更后一键确认（批量 review_status=1，清 layout_dirty） */
  @Transactional
  public ProjectItemResponse confirmDirty(Long genealogyId, Long projectId) {
    Long userId = requireUserId();
    Genealogy g = accessService.requireOwned(genealogyId, userId);
    if (!"simple".equalsIgnoreCase(g.getMode())) {
      throw new BizException(24008, "仅简易模式支持排版页内确认纳入");
    }
    Project p = requireProject(genealogyId, projectId);
    if (p.getCurrentStage() == null || p.getCurrentStage() != 4) {
      throw new BizException(24009, "仅排版阶段可确认活数据变更");
    }
    markAllPersonsReviewed(genealogyId);
    p.setLayoutDirty(0);
    p.setUpdatedAt(LocalDateTime.now());
    projectMapper.updateById(p);
    reviewService.appendBulkPassLog(genealogyId, projectId, "简易模式排版页确认纳入活数据变更");
    return toItem(p);
  }

  /** 进行中的修谱项目（未归档） */
  public Project findActive(Long genealogyId) {
    return projectMapper.selectOne(
        new LambdaQueryWrapper<Project>()
            .eq(Project::getGenealogyId, genealogyId)
            .isNull(Project::getArchivedAt)
            .orderByDesc(Project::getId)
            .last("LIMIT 1"));
  }

  /**
   * 展示用当前项目：优先进行中；若刚归档尚无下期，取最近一期（含已归档），
   * 以便族谱详情 currentStage 仍为 5（产品 §1.4）
   */
  public Project findCurrentForDisplay(Long genealogyId) {
    Project active = findActive(genealogyId);
    if (active != null) {
      return active;
    }
    return projectMapper.selectOne(
        new LambdaQueryWrapper<Project>()
            .eq(Project::getGenealogyId, genealogyId)
            .orderByDesc(Project::getBatchNo)
            .orderByDesc(Project::getId)
            .last("LIMIT 1"));
  }

  public long countByGenealogy(Long genealogyId) {
    return projectMapper.selectCount(
        new LambdaQueryWrapper<Project>().eq(Project::getGenealogyId, genealogyId));
  }

  public Integer currentStageOf(Long genealogyId) {
    Project p = findCurrentForDisplay(genealogyId);
    return p == null || p.getCurrentStage() == null ? 1 : p.getCurrentStage();
  }

  public int layoutDirtyOf(Long genealogyId) {
    Project p = findCurrentForDisplay(genealogyId);
    return p == null || p.getLayoutDirty() == null ? 0 : p.getLayoutDirty();
  }

  /** 校对/排版期改人：重置 review；排版期置 layout_dirty */
  @Transactional
  public void onLivePersonChanged(Long genealogyId) {
    Project p = findActive(genealogyId);
    if (p == null || p.getCurrentStage() == null) {
      return;
    }
    int stage = p.getCurrentStage();
    if (stage != 3 && stage != 4) {
      return;
    }
    if (stage == 4) {
      p.setLayoutDirty(1);
      p.setUpdatedAt(LocalDateTime.now());
      // 脏数据后取消版式锁定
      if (p.getFinalizedAt() != null) {
        p.setFinalizedAt(null);
        putConfig(p, "layoutLocked", false);
      }
      projectMapper.updateById(p);
    }
  }

  private void assertCanAdvance(Genealogy g, Project p, int from, int to) {
    if (!isInitialized(p)) {
      throw new BizException(24011, "请先创建修谱项目");
    }
    if (from == 1 && to == 2) {
      return;
    }
    if (from == 2 && (to == 3 || to == 4)) {
      long persons =
          personMapper.selectCount(
              new LambdaQueryWrapper<Person>()
                  .eq(Person::getGenealogyId, g.getId())
                  .eq(Person::getIsDeleted, 0));
      if (persons <= 0) {
        throw new BizException(24012, "请先录入至少 1 位族人");
      }
      return;
    }
    if (from == 3 && to == 4) {
      if ("simple".equalsIgnoreCase(g.getMode())) {
        return;
      }
      long pending =
          personMapper.selectCount(
              new LambdaQueryWrapper<Person>()
                  .eq(Person::getGenealogyId, g.getId())
                  .eq(Person::getIsDeleted, 0)
                  .and(w -> w.eq(Person::getReviewStatus, 0).or().eq(Person::getReviewStatus, 3)));
      if (pending > 0) {
        throw new BizException(24013, "仍有未审/待整改人物，请先完成校对终审");
      }
      if (!Boolean.TRUE.equals(configBool(p, "finalPassed"))) {
        throw new BizException(24026, "请先在校对页完成终审放行");
      }
      return;
    }
    if (from == 4 && to == 5) {
      if (p.getFinalizedAt() == null && !Boolean.TRUE.equals(configBool(p, "layoutLocked"))) {
        throw new BizException(24014, "请先完成版式锁定");
      }
      if (p.getLayoutDirty() != null && p.getLayoutDirty() == 1) {
        throw new BizException(24006, "活数据已变更，请先确认后再归档");
      }
      return;
    }
    throw new BizException(24001, "非法的阶段推进");
  }

  private void applyAdvance(Genealogy g, Project p, int from, int to) {
    LocalDateTime now = LocalDateTime.now();
    boolean bulkPass = "simple".equalsIgnoreCase(g.getMode()) && from == 2 && to == 4;
    // 简易：编排→排版，批量视为已校对通过（§1.4）
    if (bulkPass) {
      markAllPersonsReviewed(g.getId());
    }
    if (to == 3) {
      p.setLayoutDirty(0);
    }
    p.setCurrentStage(to);
    p.setUpdatedAt(now);
    projectMapper.updateById(p);
    if (bulkPass) {
      reviewService.appendBulkPassLog(g.getId(), p.getId(), "简易模式跳过校对，推进排版时批量通过");
    }
  }

  private void applyRollback(Project p, int from, int to) {
    LocalDateTime now = LocalDateTime.now();
    if (from == 5) {
      // 进入发布归档页时尚未执行发布；回退排版须清掉提前写下的归档时间。
      // 全局 NOT_NULL 策略下 updateById 不会把 null 写入 SET，须单独置空。
      p.setArchivedAt(null);
    }
    if (from == 4) {
      // 回退排版：解锁版式、重置定稿与终审
      p.setFinalizedAt(null);
      putConfig(p, "layoutLocked", false);
      putConfig(p, "finalPassed", false);
      putConfig(p, "finalPassedAt", null);
      p.setLayoutDirty(0);
    }
    p.setCurrentStage(to);
    p.setUpdatedAt(now);
    projectMapper.updateById(p);
    if (from == 5) {
      projectMapper.update(
          null,
          new LambdaUpdateWrapper<Project>()
              .eq(Project::getId, p.getId())
              .setSql("archived_at = null"));
    }
  }

  private void markAllPersonsReviewed(Long genealogyId) {
    personMapper.update(
        null,
        new LambdaUpdateWrapper<Person>()
            .eq(Person::getGenealogyId, genealogyId)
            .eq(Person::getIsDeleted, 0)
            .set(Person::getReviewStatus, 1)
            .set(Person::getUpdatedAt, LocalDateTime.now()));
  }

  private void applySave(Project p, ProjectSaveRequest req) {
    p.setTitle(req.getName().trim());
    p.setProjectType(req.getProjectType() == null ? 1 : req.getProjectType());
    if (req.getYearAd() != null) {
      p.setXiupuYear(String.valueOf(req.getYearAd()));
    } else if (!StringUtils.hasText(p.getXiupuYear())) {
      p.setXiupuYear(String.valueOf(LocalDateTime.now().getYear()));
    }
    p.setFanli(req.getFanliHtml());
    List<ProjectEditorSeat> editors = resolveEditors(req);
    p.setEditors(writeJson(editors));
    ObjectNode cfg = readConfigObject(p);
    if (StringUtils.hasText(req.getYearGanZhi())) {
      cfg.put("yearGanZhi", req.getYearGanZhi().trim());
    }
    cfg.put("chiefEditorByOwner", req.getChiefEditorByOwner() == null || req.getChiefEditorByOwner());
    cfg.put("chiefEditorName", nullToEmpty(req.getChiefEditorName()));
    cfg.put("chiefEditorPhone", nullToEmpty(req.getChiefEditorPhone()));
    cfg.put("initialized", req.getInitialized() == null || req.getInitialized());
    p.setLayoutConfig(writeJson(cfg));
  }

  private List<ProjectEditorSeat> resolveEditors(ProjectSaveRequest req) {
    if (req.getEditors() != null && !req.getEditors().isEmpty()) {
      List<ProjectEditorSeat> list = new ArrayList<>();
      for (ProjectEditorSeat e : req.getEditors()) {
        if (e == null || !StringUtils.hasText(e.getPhone())) {
          continue;
        }
        list.add(
            ProjectEditorSeat.builder()
                .phone(e.getPhone().trim())
                .displayName(nullToEmpty(e.getDisplayName()))
                .build());
      }
      return list;
    }
    if (req.getCollabPhones() != null) {
      List<ProjectEditorSeat> list = new ArrayList<>();
      for (String phone : req.getCollabPhones()) {
        if (!StringUtils.hasText(phone)) {
          continue;
        }
        list.add(ProjectEditorSeat.builder().phone(phone.trim()).displayName("").build());
      }
      return list;
    }
    return Collections.emptyList();
  }

  /** 流程推进/回退用：优先未归档项目；仅有已进入归档页、尚未发布快照的项目时也允许操作 */
  private Project requireStageProject(Long genealogyId) {
    Project p = findActive(genealogyId);
    if (p == null) {
      p = findCurrentForDisplay(genealogyId);
    }
    if (p == null || !isInitialized(p)) {
      throw new BizException(24011, "请先创建修谱项目");
    }
    return p;
  }

  private boolean hasPublishedSnapshot(Long projectId) {
    if (projectId == null) {
      return false;
    }
    Long count =
        snapshotMapper.selectCount(
            new LambdaQueryWrapper<VersionSnapshot>()
                .eq(VersionSnapshot::getProjectId, projectId)
                .eq(VersionSnapshot::getIsArchived, 1));
    return count != null && count > 0;
  }

  private Project requireProject(Long genealogyId, Long projectId) {
    Project p = projectMapper.selectById(projectId);
    if (p == null || !genealogyId.equals(p.getGenealogyId())) {
      throw new BizException(24000, "修谱项目不存在");
    }
    return p;
  }

  private int nextBatchNo(Long genealogyId) {
    Project last =
        projectMapper.selectOne(
            new LambdaQueryWrapper<Project>()
                .eq(Project::getGenealogyId, genealogyId)
                .orderByDesc(Project::getBatchNo)
                .last("LIMIT 1"));
    return last == null || last.getBatchNo() == null ? 1 : last.getBatchNo() + 1;
  }

  private static Integer nextStage(String mode, int current) {
    if (current >= 5) {
      return null;
    }
    if ("simple".equalsIgnoreCase(mode) && current == 2) {
      return 4;
    }
    return current + 1;
  }

  private static Integer prevStage(String mode, int current) {
    if (current <= 1) {
      return null;
    }
    if ("simple".equalsIgnoreCase(mode) && current == 4) {
      return 2;
    }
    return current - 1;
  }

  private boolean isInitialized(Project p) {
    if (Boolean.TRUE.equals(configBool(p, "initialized"))) {
      return true;
    }
    return StringUtils.hasText(p.getTitle());
  }

  private ProjectInfoResponse emptyDraft() {
    int year = LocalDateTime.now().getYear();
    return ProjectInfoResponse.builder()
        .name("")
        .yearGanZhi("")
        .yearAd(year)
        .projectType(1)
        .fanliHtml("")
        .collabPhones(List.of())
        .chiefEditorByOwner(true)
        .chiefEditorName("")
        .chiefEditorPhone("")
        .editors(List.of())
        .initialized(false)
        .currentStage(1)
        .layoutDirty(0)
        .layoutLocked(false)
        .layoutType("dieji")
        .volumeConfig(defaultVolumeConfig())
        .build();
  }

  private ProjectInfoResponse toInfo(Project p) {
    List<ProjectEditorSeat> editors = readEditors(p);
    int yearAd;
    try {
      yearAd =
          StringUtils.hasText(p.getXiupuYear())
              ? Integer.parseInt(p.getXiupuYear().replaceAll("[^0-9]", ""))
              : LocalDateTime.now().getYear();
    } catch (Exception e) {
      yearAd = LocalDateTime.now().getYear();
    }
    return ProjectInfoResponse.builder()
        .id(p.getId())
        .name(nullToEmpty(p.getTitle()))
        .yearGanZhi(nullToEmpty(configText(p, "yearGanZhi")))
        .yearAd(yearAd)
        .projectType(p.getProjectType() == null ? 1 : p.getProjectType())
        .fanliHtml(nullToEmpty(p.getFanli()))
        .collabPhones(editors.stream().map(ProjectEditorSeat::getPhone).toList())
        .chiefEditorByOwner(
            configBool(p, "chiefEditorByOwner") == null
                || Boolean.TRUE.equals(configBool(p, "chiefEditorByOwner")))
        .chiefEditorName(nullToEmpty(configText(p, "chiefEditorName")))
        .chiefEditorPhone(nullToEmpty(configText(p, "chiefEditorPhone")))
        .editors(editors)
        .initialized(isInitialized(p))
        .currentStage(p.getCurrentStage() == null ? 1 : p.getCurrentStage())
        .layoutDirty(p.getLayoutDirty() == null ? 0 : p.getLayoutDirty())
        .layoutLocked(
            p.getFinalizedAt() != null || Boolean.TRUE.equals(configBool(p, "layoutLocked")))
        .layoutType(StringUtils.hasText(p.getLayoutType()) ? p.getLayoutType() : "dieji")
        .volumeConfig(readVolumeConfig(p))
        .build();
  }

  /**
   * 保存成册版式参数到 layout_config.volume · 产品 §3.4（锁定后仍可微调样式）
   */
  @Transactional
  public ProjectInfoResponse saveVolumeConfig(
      Long genealogyId, Long projectId, LayoutVolumeConfigRequest req) {
    Long userId = requireUserId();
    accessService.requireOwned(genealogyId, userId);
    Project p = requireProject(genealogyId, projectId);
    if (p.getCurrentStage() == null || p.getCurrentStage() < 4) {
      throw new BizException(24024, "请先进入智能排版阶段");
    }
    // 空 body / {} 会把版式静默写成默认值，前端表现为「保存后还原」
    if (req == null
        || (req.getPaper() == null
            && req.getMargin() == null
            && req.getGeometryUnit() == null
            && req.getBindingType() == null
            && req.getBodySize() == null)) {
      throw new BizException(24025, "版式参数请求体为空，请重试保存");
    }
    LayoutVolumeConfigResponse normalized = normalizeVolume(req);
    ObjectNode cfg = readConfigObject(p);
    cfg.set("volume", objectMapper.valueToTree(normalized));
    p.setLayoutConfig(writeJson(cfg));
    p.setUpdatedAt(LocalDateTime.now());
    projectMapper.updateById(p);
    return toInfo(p);
  }

  private LayoutVolumeConfigResponse readVolumeConfig(Project p) {
    ObjectNode cfg = readConfigObject(p);
    JsonNode vol = cfg.get("volume");
    if (vol == null || !vol.isObject()) {
      return defaultVolumeConfig();
    }
    try {
      LayoutVolumeConfigRequest raw = objectMapper.treeToValue(vol, LayoutVolumeConfigRequest.class);
      return normalizeVolume(raw);
    } catch (Exception e) {
      return defaultVolumeConfig();
    }
  }

  /** 与前端 VOLUME_PX_PER_MM 一致：family-tree-chart 纸张按 96dpi */
  private static final double VOLUME_PX_PER_MM = 96.0 / 25.4;

  private static LayoutVolumeConfigResponse defaultVolumeConfig() {
    return LayoutVolumeConfigResponse.builder()
        .paper("a3_landscape")
        .geometryUnit("mm")
        .margin(14.8)
        .topMargin(10.6)
        .bottomMargin(8.5)
        .bindingType("none")
        .bindingOffset(0)
        .stapleCount(2)
        .sewingHoles(6)
        .bodyFontFamily(
            "\"SimSun\", \"Songti SC\", \"STSong\", \"Noto Serif CJK SC\", \"Source Han Serif SC\", serif")
        .titleFontFamily(
            "\"SimHei\", \"Heiti SC\", \"STHeiti\", \"Microsoft YaHei\", \"PingFang SC\", sans-serif")
        .bodySize(18.67)
        .headingSize(34.67)
        .punctEnable(true)
        .punctColor("#1a1208")
        .tocMaxLevel(1)
        .compiler("")
        .compileDate("")
        .tree(defaultTreeConfig())
        .register(defaultRegisterConfig())
        .build();
  }

  private static VolumeTreeConfig defaultTreeConfig() {
    VolumeTreeConfig tree = new VolumeTreeConfig();
    tree.setShowRank(true);
    tree.setShowInherit(true);
    tree.setSpouseFormat("full");
    tree.setGapX(26d);
    tree.setGapY(67d);
    tree.setMainSize(12d);
    tree.setAuxSize(8d);
    tree.setSpGap(8);
    tree.setPadding(40);
    return tree;
  }

  private static VolumeRegisterConfig defaultRegisterConfig() {
    VolumeRegisterConfig register = new VolumeRegisterConfig();
    register.setNameSize(28d);
    register.setBioSize(14d);
    register.setBioLineSpacing(1.15d);
    register.setNameFontWeight("bold");
    register.setNameFontFamily("");
    register.setBioFontFamily("");
    return register;
  }

  private LayoutVolumeConfigResponse normalizeVolume(LayoutVolumeConfigRequest req) {
    LayoutVolumeConfigResponse d = defaultVolumeConfig();
    if (req == null) {
      return d;
    }
    String paper = req.getPaper() == null ? d.getPaper() : req.getPaper().trim();
    if (!"a3_landscape".equals(paper) && !"a4_landscape".equals(paper)) {
      paper = d.getPaper();
    }
    String bindingType =
        req.getBindingType() == null ? d.getBindingType() : req.getBindingType().trim();
    if (!"none".equals(bindingType)
        && !"staple".equals(bindingType)
        && !"sewing".equals(bindingType)
        && !"perfect".equals(bindingType)) {
      bindingType = d.getBindingType();
    }
    int toc = req.getTocMaxLevel() == null ? d.getTocMaxLevel() : req.getTocMaxLevel();
    if (toc != 0 && toc != 1) {
      toc = 1;
    }
    String compiler = req.getCompiler() == null ? "" : req.getCompiler().trim();
    if (compiler.length() > 64) {
      compiler = compiler.substring(0, 64);
    }
    String compileDate = req.getCompileDate() == null ? "" : req.getCompileDate().trim();
    if (compileDate.length() > 32) {
      compileDate = compileDate.substring(0, 32);
    }

    boolean alreadyMm = isVolumeGeometryMm(req);
    double marginMm = toMarginMm(req.getMargin(), alreadyMm, d.getMargin());
    double topMm = toMarginMm(req.getTopMargin(), alreadyMm, d.getTopMargin());
    double bottomMm = toMarginMm(req.getBottomMargin(), alreadyMm, d.getBottomMargin());

    return LayoutVolumeConfigResponse.builder()
        .paper(paper)
        .geometryUnit("mm")
        .margin(clampDouble(marginMm, 4, 32, d.getMargin()))
        .topMargin(clampDouble(topMm, 4, 37, d.getTopMargin()))
        .bottomMargin(clampDouble(bottomMm, 4, 32, d.getBottomMargin()))
        .bindingType(bindingType)
        .bindingOffset(clampInt(req.getBindingOffset(), 0, 15, d.getBindingOffset()))
        .stapleCount(clampInt(req.getStapleCount(), 2, 5, d.getStapleCount()))
        .sewingHoles(clampInt(req.getSewingHoles(), 3, 12, d.getSewingHoles()))
        .bodyFontFamily(sanitizeFontFamily(req.getBodyFontFamily(), d.getBodyFontFamily()))
        .titleFontFamily(sanitizeFontFamily(req.getTitleFontFamily(), d.getTitleFontFamily()))
        .bodySize(clampDouble(req.getBodySize(), 12, 40, d.getBodySize()))
        .headingSize(clampDouble(req.getHeadingSize(), 20, 48, d.getHeadingSize()))
        .punctEnable(req.getPunctEnable() == null ? d.getPunctEnable() : req.getPunctEnable())
        .punctColor(sanitizeHexColor(req.getPunctColor(), d.getPunctColor()))
        .tocMaxLevel(toc)
        .compiler(compiler)
        .compileDate(compileDate)
        .tree(normalizeTree(req.getTree(), d.getTree()))
        .register(normalizeRegister(req.getRegister(), d.getRegister()))
        .build();
  }

  private static VolumeTreeConfig normalizeTree(VolumeTreeConfig raw, VolumeTreeConfig d) {
    VolumeTreeConfig out = new VolumeTreeConfig();
    out.setShowRank(raw == null || raw.getShowRank() == null ? d.getShowRank() : raw.getShowRank());
    out.setShowInherit(
        raw == null || raw.getShowInherit() == null ? d.getShowInherit() : raw.getShowInherit());
    String spouse = raw == null || raw.getSpouseFormat() == null ? "" : raw.getSpouseFormat().trim();
    out.setSpouseFormat("surname".equals(spouse) ? "surname" : "full");
    out.setGapX(clampDouble(raw == null ? null : raw.getGapX(), 8, 80, d.getGapX()));
    out.setGapY(clampDouble(raw == null ? null : raw.getGapY(), 40, 140, d.getGapY()));
    out.setMainSize(clampDouble(raw == null ? null : raw.getMainSize(), 8, 28, d.getMainSize()));
    out.setAuxSize(clampDouble(raw == null ? null : raw.getAuxSize(), 6, 25, d.getAuxSize()));
    out.setSpGap(clampInt(raw == null ? null : raw.getSpGap(), 0, 36, d.getSpGap()));
    out.setPadding(clampInt(raw == null ? null : raw.getPadding(), 0, 120, d.getPadding()));
    return out;
  }

  private static VolumeRegisterConfig normalizeRegister(
      VolumeRegisterConfig raw, VolumeRegisterConfig d) {
    VolumeRegisterConfig out = new VolumeRegisterConfig();
    out.setNameSize(clampDouble(raw == null ? null : raw.getNameSize(), 16, 48, d.getNameSize()));
    out.setBioSize(clampDouble(raw == null ? null : raw.getBioSize(), 10, 24, d.getBioSize()));
    out.setBioLineSpacing(
        clampDouble(raw == null ? null : raw.getBioLineSpacing(), 1, 2, d.getBioLineSpacing()));
    String weight = raw == null || raw.getNameFontWeight() == null ? "" : raw.getNameFontWeight().trim();
    out.setNameFontWeight("normal".equals(weight) ? "normal" : "bold");
    out.setNameFontFamily(
        sanitizeFontFamily(raw == null ? "" : raw.getNameFontFamily(), d.getNameFontFamily()));
    out.setBioFontFamily(
        sanitizeFontFamily(raw == null ? "" : raw.getBioFontFamily(), d.getBioFontFamily()));
    return out;
  }

  private static String sanitizeHexColor(String raw, String fallback) {
    if (raw == null) {
      return fallback == null ? "#1a1208" : fallback;
    }
    String s = raw.trim();
    if (s.matches("#[0-9a-fA-F]{6}")) {
      return s.toLowerCase();
    }
    return fallback == null ? "#1a1208" : fallback;
  }

  /**
   * 仅存 CSS 族名/回退栈，截断并剔除控制字符。
   * null=未传 → 默认；空串=用户选「系统默认」→ 原样保留，勿回落成宋体/黑体。
   */
  private static String sanitizeFontFamily(String raw, String fallback) {
    if (raw == null) {
      return fallback == null ? "" : fallback;
    }
    String s = raw.replaceAll("[\\u0000-\\u001f<>]", "").trim();
    if (s.length() > 200) {
      s = s.substring(0, 200);
    }
    return s;
  }

  /**
   * geometryUnit=mm，或无标记但边距数值已在 mm 常用范围（≤35）→ 视为毫米；
   * 仅 geometryUnit=px，或无标记且出现 >35 的旧 px 值时才换算。
   */
  private static boolean isVolumeGeometryMm(LayoutVolumeConfigRequest req) {
    if ("mm".equalsIgnoreCase(req.getGeometryUnit())) {
      return true;
    }
    if ("px".equalsIgnoreCase(req.getGeometryUnit())) {
      return false;
    }
    return !looksLikeLegacyPx(req.getMargin())
        && !looksLikeLegacyPx(req.getTopMargin())
        && !looksLikeLegacyPx(req.getBottomMargin());
  }

  private static boolean looksLikeLegacyPx(Double v) {
    return v != null && !v.isNaN() && v > 35;
  }

  /** 历史 px 边距按 96dpi → mm */
  private static double toMarginMm(Double raw, boolean alreadyMm, double fallbackMm) {
    if (raw == null || raw.isNaN()) {
      return fallbackMm;
    }
    if (alreadyMm) {
      return round1(raw);
    }
    return round1(raw / VOLUME_PX_PER_MM);
  }

  private static double round1(double v) {
    return Math.round(v * 10.0) / 10.0;
  }

  private static int clampInt(Integer v, int min, int max, int fallback) {
    if (v == null) return fallback;
    return Math.min(max, Math.max(min, v));
  }

  private static double clampDouble(Double v, double min, double max, double fallback) {
    if (v == null || v.isNaN()) return fallback;
    return Math.min(max, Math.max(min, v));
  }

  private ProjectItemResponse toItem(Project p) {
    return ProjectItemResponse.builder()
        .id(p.getId())
        .genealogyId(p.getGenealogyId())
        .projectType(p.getProjectType())
        .batchNo(p.getBatchNo())
        .title(p.getTitle())
        .currentStage(p.getCurrentStage())
        .layoutDirty(p.getLayoutDirty() == null ? 0 : p.getLayoutDirty())
        .layoutLocked(
            p.getFinalizedAt() != null || Boolean.TRUE.equals(configBool(p, "layoutLocked")))
        .layoutType(p.getLayoutType())
        .archived(p.getArchivedAt() != null)
        .createdAt(DateTimes.format(p.getCreatedAt()))
        .updatedAt(DateTimes.format(p.getUpdatedAt()))
        .archivedAt(DateTimes.format(p.getArchivedAt()))
        .build();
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
    } else if (value instanceof Integer i) {
      cfg.put(key, i);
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

  private List<ProjectEditorSeat> readEditors(Project p) {
    try {
      if (!StringUtils.hasText(p.getEditors())) {
        return List.of();
      }
      return objectMapper.readValue(p.getEditors(), new TypeReference<>() {});
    } catch (Exception e) {
      return List.of();
    }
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

  private Long requireUserId() {
    Long id = UserContext.getUserId();
    if (id == null) {
      throw new BizException(401, "未登录");
    }
    return id;
  }
}
