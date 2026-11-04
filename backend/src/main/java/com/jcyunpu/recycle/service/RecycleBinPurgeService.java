package com.jcyunpu.recycle.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.jcyunpu.attachment.entity.Attachment;
import com.jcyunpu.attachment.mapper.AttachmentMapper;
import com.jcyunpu.common.config.JcyunpuProperties;
import com.jcyunpu.common.util.DateTimes;
import com.jcyunpu.genealogy.entity.Genealogy;
import com.jcyunpu.genealogy.mapper.GenealogyMapper;
import com.jcyunpu.person.entity.Person;
import com.jcyunpu.person.mapper.PersonMapper;
import com.jcyunpu.quota.service.QuotaService;
import com.jcyunpu.recycle.dto.RecyclePurgeResult;
import com.jcyunpu.storage.ObjectStorage;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 回收站期满清理 · 产品 §1.3.1；架构 Spring Schedule / auto_purge
 *
 * <ul>
 *   <li>族谱：status 2→3（软删封存，不物理删）
 *   <li>人物/附件：释额度 + purged_at；附件删 OSS；元数据保留可审计
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RecycleBinPurgeService {

  private static final int BATCH = 200;
  /** 系统自动操作记流水用的占位操作者 */
  private static final long SYSTEM_OPERATOR = 0L;

  private final JcyunpuProperties properties;
  private final GenealogyMapper genealogyMapper;
  private final PersonMapper personMapper;
  private final AttachmentMapper attachmentMapper;
  private final QuotaService quotaService;
  private final ObjectStorage objectStorage;

  @Scheduled(cron = "${jcyunpu.recycle.cron:0 15 3 * * ?}")
  public void scheduledPurge() {
    if (!properties.getRecycle().isScheduleEnabled()) {
      return;
    }
    RecyclePurgeResult r = purgeExpired();
    log.info(
        "[recycle-purge] genealogy={} person={} attachment={} cutoff={}",
        r.getGenealogyCount(),
        r.getPersonCount(),
        r.getAttachmentCount(),
        r.getCutoff());
  }

  /** 扫描并处理已过 retentionDays 的回收站数据 */
  @Transactional
  public RecyclePurgeResult purgeExpired() {
    int days = Math.max(1, properties.getRecycle().getRetentionDays());
    LocalDateTime cutoff = LocalDateTime.now().minusDays(days);
    int g = purgeGenealogies(cutoff);
    int p = purgePersons(cutoff);
    int a = purgeAttachments(cutoff);
    return RecyclePurgeResult.builder()
        .genealogyCount(g)
        .personCount(p)
        .attachmentCount(a)
        .cutoff(DateTimes.format(cutoff))
        .build();
  }

  private int purgeGenealogies(LocalDateTime cutoff) {
    List<Genealogy> list =
        genealogyMapper.selectList(
            new LambdaQueryWrapper<Genealogy>()
                .eq(Genealogy::getStatus, 2)
                .isNotNull(Genealogy::getDeletedAt)
                .le(Genealogy::getDeletedAt, cutoff)
                .orderByAsc(Genealogy::getId)
                .last("LIMIT " + BATCH));
    LocalDateTime now = LocalDateTime.now();
    for (Genealogy g : list) {
      g.setStatus(3);
      g.setUpdatedAt(now);
      genealogyMapper.updateById(g);
    }
    return list.size();
  }

  private int purgePersons(LocalDateTime cutoff) {
    List<Person> list = personMapper.selectExpiredTrash(cutoff, BATCH);
    LocalDateTime now = LocalDateTime.now();
    for (Person p : list) {
      Genealogy g = genealogyMapper.selectById(p.getGenealogyId());
      Long tenantId = g == null ? null : g.getTenantId();
      Long op = p.getUpdatedBy() != null ? p.getUpdatedBy() : SYSTEM_OPERATOR;
      if (tenantId != null) {
        quotaService.releasePersonAuto(tenantId, p.getGenealogyId(), op, 1);
      }
      personMapper.markPurged(p.getId(), now, now);
    }
    return list.size();
  }

  private int purgeAttachments(LocalDateTime cutoff) {
    List<Attachment> list = attachmentMapper.selectExpiredTrash(cutoff, BATCH);
    LocalDateTime now = LocalDateTime.now();
    for (Attachment a : list) {
      Genealogy g = genealogyMapper.selectById(a.getGenealogyId());
      Long tenantId = g == null ? null : g.getTenantId();
      Long op = a.getUploadUserId() != null ? a.getUploadUserId() : SYSTEM_OPERATOR;
      try {
        if (a.getStoragePath() != null) {
          objectStorage.deleteObject(a.getStoragePath());
        }
      } catch (Exception e) {
        log.warn(
            "[recycle-purge] delete object failed id={} path={}", a.getId(), a.getStoragePath(), e);
      }
      if (tenantId != null) {
        quotaService.releaseStorageAuto(
            tenantId, a.getGenealogyId(), op, a.getFileSize() == null ? 0 : a.getFileSize());
      }
      attachmentMapper.update(
          null,
          new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<Attachment>()
              .eq(Attachment::getId, a.getId())
              .isNull(Attachment::getPurgedAt)
              .set(Attachment::getPurgedAt, now)
              .set(Attachment::getUpdatedAt, now));
    }
    return list.size();
  }
}
