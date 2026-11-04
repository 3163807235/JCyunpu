package com.jcyunpu.archive.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.jcyunpu.archive.dto.ArchivePublishRequest;
import com.jcyunpu.archive.dto.SnapshotItemResponse;
import com.jcyunpu.archive.entity.VersionSnapshot;
import com.jcyunpu.archive.mapper.VersionSnapshotMapper;
import com.jcyunpu.attachment.entity.Attachment;
import com.jcyunpu.attachment.mapper.AttachmentMapper;
import com.jcyunpu.common.context.UserContext;
import com.jcyunpu.common.exception.BizException;
import com.jcyunpu.common.util.DateTimes;
import com.jcyunpu.genealogy.entity.Genealogy;
import com.jcyunpu.genealogy.mapper.GenealogyMapper;
import com.jcyunpu.genealogy.service.GenealogyAccessService;
import com.jcyunpu.person.entity.Person;
import com.jcyunpu.person.mapper.PersonMapper;
import com.jcyunpu.project.entity.Project;
import com.jcyunpu.project.service.ProjectService;
import com.jcyunpu.relationship.entity.Relationship;
import com.jcyunpu.relationship.mapper.RelationshipMapper;
import com.jcyunpu.storage.ObjectStorage;
import com.jcyunpu.user.entity.UserAccount;
import com.jcyunpu.user.mapper.UserAccountMapper;
import java.io.ByteArrayInputStream;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 发布归档与版本快照 · 产品 §1.7.6 / §1.7.18；OpenAPI §9
 */
@Service
@RequiredArgsConstructor
public class ArchiveService {

  private final VersionSnapshotMapper snapshotMapper;
  private final ProjectService projectService;
  private final GenealogyAccessService accessService;
  private final GenealogyMapper genealogyMapper;
  private final PersonMapper personMapper;
  private final RelationshipMapper relationshipMapper;
  private final AttachmentMapper attachmentMapper;
  private final UserAccountMapper userAccountMapper;
  private final ObjectStorage objectStorage;
  private final ObjectMapper objectMapper;

  public List<SnapshotItemResponse> listVersions(Long genealogyId) {
    Long userId = requireUserId();
    Genealogy g = accessService.requireActiveAccessible(genealogyId, userId);
    return snapshotMapper
        .selectList(
            new LambdaQueryWrapper<VersionSnapshot>()
                .eq(VersionSnapshot::getGenealogyId, genealogyId)
                .eq(VersionSnapshot::getIsArchived, 1)
                .orderByDesc(VersionSnapshot::getBatchNo)
                .orderByDesc(VersionSnapshot::getId))
        .stream()
        .map(s -> toItem(s, g))
        .toList();
  }

  @Transactional
  public SnapshotItemResponse publish(Long genealogyId, Long projectId, ArchivePublishRequest req) {
    Long userId = requireUserId();
    Genealogy g = accessService.requireOwned(genealogyId, userId);

    long exists =
        snapshotMapper.selectCount(
            new LambdaQueryWrapper<VersionSnapshot>()
                .eq(VersionSnapshot::getGenealogyId, genealogyId)
                .eq(VersionSnapshot::getProjectId, projectId)
                .eq(VersionSnapshot::getIsArchived, 1));
    if (exists > 0) {
      throw new BizException(26001, "该修谱项目已发布归档，请新建续修");
    }

    Project p = projectService.archiveForPublish(genealogyId, projectId);

    if (req != null && req.getPrivacy() != null) {
      int privacy = req.getPrivacy();
      if (privacy < 1 || privacy > 3) {
        throw new BizException(26002, "公示范围无效");
      }
      g.setPrivacyMode(privacy);
      g.setUpdatedAt(LocalDateTime.now());
      genealogyMapper.updateById(g);
    }

    List<Person> persons =
        personMapper.selectList(
            new LambdaQueryWrapper<Person>()
                .eq(Person::getGenealogyId, genealogyId)
                .eq(Person::getIsDeleted, 0)
                .orderByAsc(Person::getGeneration)
                .orderByAsc(Person::getId));
    List<Relationship> relations =
        relationshipMapper.selectList(
            new LambdaQueryWrapper<Relationship>()
                .eq(Relationship::getGenealogyId, genealogyId)
                .eq(Relationship::getIsDeleted, 0));
    List<Attachment> attachments =
        attachmentMapper.selectList(
            new LambdaQueryWrapper<Attachment>()
                .eq(Attachment::getGenealogyId, genealogyId)
                .eq(Attachment::getDeletedFlag, 0));

    int personCount = persons.size();
    int relationCount = relations.size();
    int chapterCount = 0;
    int pageCount = Math.max(1, (personCount + 19) / 20);
    String layoutType = StringUtils.hasText(p.getLayoutType()) ? p.getLayoutType() : "dieji";
    int batchNo = p.getBatchNo() == null ? 1 : p.getBatchNo();
    String versionName = g.getName() + "·第" + batchNo + "期归档";
    String summaryRaw = req == null ? null : req.getSummary();
    String summary;
    if (summaryRaw != null && StringUtils.hasText(summaryRaw)) {
      summary = summaryRaw.trim();
    } else {
      summary =
          "人物 "
              + personCount
              + " 人，章节 "
              + chapterCount
              + "，关系 "
              + relationCount
              + "，版式"
              + ("dieji".equals(layoutType) ? "牒记式" : layoutType);
    }

    LocalDateTime now = LocalDateTime.now();
    VersionSnapshot snap = new VersionSnapshot();
    snap.setGenealogyId(genealogyId);
    snap.setProjectId(projectId);
    snap.setBatchNo(batchNo);
    snap.setVersionName(versionName);
    snap.setLayoutType(layoutType);
    snap.setTotalPersons(personCount);
    snap.setTotalPages(pageCount);
    snap.setSummary(summary);
    snap.setArchiveUserId(userId);
    snap.setDataSnapshotPath("pending");
    snap.setIsArchived(1);
    snap.setCreatedAt(now);
    snap.setArchivedAt(now);
    snapshotMapper.insert(snap);

    String objectKey = "snapshots/g/" + genealogyId + "/" + snap.getId() + ".json";
    try {
      ObjectNode root = objectMapper.createObjectNode();
      root.put("genealogyId", genealogyId);
      root.put("projectId", projectId);
      root.put("batchNo", batchNo);
      root.put("versionName", versionName);
      root.put("layoutType", layoutType);
      root.put("archivedAt", DateTimes.format(now));
      root.set("persons", objectMapper.valueToTree(persons));
      root.set("relationships", objectMapper.valueToTree(relations));
      ArrayNode attMeta = root.putArray("attachments");
      for (Attachment a : attachments) {
        ObjectNode n = attMeta.addObject();
        n.put("id", a.getId());
        n.put("fileName", a.getFileName());
        n.put("fileType", a.getFileType());
        n.put("fileSize", a.getFileSize() == null ? 0L : a.getFileSize());
        n.put("attachmentType", a.getAttachmentType());
        n.put("storagePath", a.getStoragePath());
        if (a.getBindPersonId() != null) {
          n.put("bindPersonId", a.getBindPersonId());
        }
      }
      Map<String, Object> counts = new HashMap<>();
      counts.put("personCount", personCount);
      counts.put("relationCount", relationCount);
      counts.put("chapterCount", chapterCount);
      counts.put("attachmentCount", attachments.size());
      counts.put("pageCount", pageCount);
      root.set("counts", objectMapper.valueToTree(counts));
      byte[] bytes = objectMapper.writeValueAsBytes(root);
      objectStorage.putObject(
          objectKey, new ByteArrayInputStream(bytes), bytes.length, "application/json");
    } catch (Exception e) {
      throw new BizException(26003, "写入版本快照失败");
    }

    snap.setDataSnapshotPath(objectKey);
    snapshotMapper.updateById(snap);

    // 归档基线：变更标记清零，供后续续修增补清单（产品 §1.7.18）
    personMapper.update(
        null,
        new LambdaUpdateWrapper<Person>()
            .eq(Person::getGenealogyId, genealogyId)
            .eq(Person::getIsDeleted, 0)
            .set(Person::getIsChangedSinceArchive, 0)
            .set(Person::getUpdatedAt, now));

    g = genealogyMapper.selectById(genealogyId);
    return toItem(snap, g);
  }

  private SnapshotItemResponse toItem(VersionSnapshot s, Genealogy g) {
    String operator = "拥有者";
    if (s.getArchiveUserId() != null) {
      UserAccount u = userAccountMapper.selectById(s.getArchiveUserId());
      if (u != null && StringUtils.hasText(u.getNickname())) {
        operator = u.getNickname();
      } else if (u != null && StringUtils.hasText(u.getPhone())) {
        operator = u.getPhone();
      }
    }
    String summary = s.getSummary() == null ? "" : s.getSummary();
    return SnapshotItemResponse.builder()
        .id(s.getId())
        .genealogyId(s.getGenealogyId())
        .batchNo(s.getBatchNo())
        .title(s.getVersionName())
        .layoutType(s.getLayoutType())
        .pageCount(s.getTotalPages() == null ? 0 : s.getTotalPages())
        .personCount(s.getTotalPersons() == null ? 0 : s.getTotalPersons())
        .chapterCount(parseSummaryInt(summary, "章节"))
        .relationCount(parseSummaryInt(summary, "关系"))
        .privacy(g.getPrivacyMode())
        .operator(operator)
        .createdAt(DateTimes.format(s.getArchivedAt() != null ? s.getArchivedAt() : s.getCreatedAt()))
        .summary(s.getSummary())
        .build();
  }

  private static int parseSummaryInt(String summary, String label) {
    int i = summary.indexOf(label);
    if (i < 0) {
      return 0;
    }
    int start = i + label.length();
    while (start < summary.length() && Character.isWhitespace(summary.charAt(start))) {
      start++;
    }
    int end = start;
    while (end < summary.length() && Character.isDigit(summary.charAt(end))) {
      end++;
    }
    if (end == start) {
      return 0;
    }
    try {
      return Integer.parseInt(summary.substring(start, end));
    } catch (NumberFormatException e) {
      return 0;
    }
  }

  private Long requireUserId() {
    Long userId = UserContext.getUserId();
    if (userId == null) {
      throw new BizException(401, "未登录");
    }
    return userId;
  }
}
