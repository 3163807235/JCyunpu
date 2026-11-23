package com.jcyunpu.task.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.jcyunpu.common.context.UserContext;
import com.jcyunpu.common.exception.BizException;
import com.jcyunpu.common.util.DateTimes;
import com.jcyunpu.genealogy.entity.Genealogy;
import com.jcyunpu.genealogy.service.GenealogyAccessService;
import com.jcyunpu.person.entity.Person;
import com.jcyunpu.person.mapper.PersonMapper;
import com.jcyunpu.project.entity.Project;
import com.jcyunpu.project.mapper.ProjectMapper;
import com.jcyunpu.quota.service.QuotaService;
import com.jcyunpu.storage.LocalObjectStorage;
import com.jcyunpu.storage.ObjectStorage;
import com.jcyunpu.subscription.entity.Subscription;
import com.jcyunpu.task.dto.PdfCreateRequest;
import com.jcyunpu.task.dto.TaskItemResponse;
import com.jcyunpu.task.entity.AsyncTask;
import com.jcyunpu.task.mapper.AsyncTaskMapper;
import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * PDF 导出任务 · OpenAPI §9 产品 §1.12
 * 前端提交成册 SVG 页 → Playwright pdf-worker 合成完整多页 PDF
 */
@Service
@RequiredArgsConstructor
public class PdfExportService {

  private final AsyncTaskMapper taskMapper;
  private final ProjectMapper projectMapper;
  private final PersonMapper personMapper;
  private final GenealogyAccessService accessService;
  private final QuotaService quotaService;
  private final ObjectStorage objectStorage;
  private final ObjectProvider<LocalObjectStorage> localStorage;
  private final PdfWorkerClient pdfWorkerClient;

  @Transactional
  public TaskItemResponse createPdf(Long genealogyId, Long projectId, PdfCreateRequest body) {
    Long userId = requireUserId();
    Genealogy g = accessService.requireOwned(genealogyId, userId);
    Project p = requireProject(genealogyId, projectId);
    if (p.getLayoutDirty() != null && p.getLayoutDirty() == 1) {
      throw new BizException(26010, "活数据已变更，禁止导出 PDF");
    }
    if (p.getFinalizedAt() == null) {
      throw new BizException(26011, "请先锁定版式后再导出 PDF");
    }
    Subscription sub = quotaService.requireActiveSubscription(g.getTenantId());
    boolean printOk = sub.getAllowPdfExport() != null && sub.getAllowPdfExport() == 1;

    long pending =
        personMapper.selectCount(
            new LambdaQueryWrapper<Person>()
                .eq(Person::getGenealogyId, genealogyId)
                .eq(Person::getIsDeleted, 0)
                .and(w -> w.eq(Person::getReviewStatus, 0).or().eq(Person::getReviewStatus, 3)));
    if (pending > 0) {
      throw new BizException(26012, "存在未审核或待整改人物，禁止导出");
    }

    List<String> pages = body == null ? null : body.getSvgPages();
    if (pages == null || pages.isEmpty()) {
      throw new BizException(26020, "缺少成册页数据，请从智能排版刷新预览后再导出");
    }
    if (pages.size() > 800) {
      throw new BizException(26021, "成册页数过多，请分卷导出");
    }
    if (!pdfWorkerClient.isConfigured()) {
      throw new BizException(26018, "未配置 PDF Worker，请设置 PDF_WORKER_URL 并启动 pdf-worker");
    }

    LocalDateTime now = LocalDateTime.now();
    AsyncTask task = new AsyncTask();
    task.setTaskType("pdf");
    task.setGenealogyId(genealogyId);
    task.setProjectId(projectId);
    task.setStatus(1);
    task.setCreatedBy(userId);
    task.setCreatedAt(now);
    task.setUpdatedAt(now);
    taskMapper.insert(task);

    String objectKey = "pdf/g/" + genealogyId + "/task-" + task.getId() + ".pdf";
    try {
      String watermark = printOk ? null : "家传云谱试用版";
      byte[] pdf =
          pdfWorkerClient.render(
              pages,
              watermark,
              body.getPageWidthPx(),
              body.getPageHeightPx());
      objectStorage.putObject(
          objectKey, new ByteArrayInputStream(pdf), pdf.length, "application/pdf");
      task.setStatus(2);
      task.setResultPath(objectKey);
      task.setUpdatedAt(LocalDateTime.now());
      taskMapper.updateById(task);
    } catch (BizException e) {
      fail(task, e.getMessage());
      throw e;
    } catch (Exception e) {
      fail(task, "PDF 生成失败");
      throw new BizException(26013, "PDF 生成失败");
    }
    return toItem(task);
  }

  public TaskItemResponse get(Long taskId) {
    Long userId = requireUserId();
    AsyncTask t = taskMapper.selectById(taskId);
    if (t == null) {
      throw new BizException(26014, "任务不存在");
    }
    if (t.getGenealogyId() != null) {
      accessService.requireAccess(accessService.requireActive(t.getGenealogyId()), userId);
    } else if (!userId.equals(t.getCreatedBy())) {
      throw new BizException(403, "无权查看该任务");
    }
    return toItem(t);
  }

  public List<TaskItemResponse> listPdfJobs(Long genealogyId) {
    Long userId = requireUserId();
    accessService.requireAccess(accessService.requireActive(genealogyId), userId);
    return taskMapper
        .selectList(
            new LambdaQueryWrapper<AsyncTask>()
                .eq(AsyncTask::getGenealogyId, genealogyId)
                .eq(AsyncTask::getTaskType, "pdf")
                .orderByDesc(AsyncTask::getId)
                .last("LIMIT 20"))
        .stream()
        .map(this::toItem)
        .toList();
  }

  public Resource openResult(Long taskId) {
    Long userId = requireUserId();
    AsyncTask t = taskMapper.selectById(taskId);
    if (t == null || t.getStatus() == null || t.getStatus() != 2 || !StringUtils.hasText(t.getResultPath())) {
      throw new BizException(26015, "文件尚未就绪");
    }
    if (t.getGenealogyId() != null) {
      accessService.requireAccess(accessService.requireActive(t.getGenealogyId()), userId);
    } else if (!userId.equals(t.getCreatedBy())) {
      throw new BizException(403, "无权下载");
    }
    LocalObjectStorage local = localStorage.getIfAvailable();
    if (local == null) {
      throw new BizException(26016, "当前存储不支持本地下载，请使用 downloadUrl");
    }
    var path = local.resolve(t.getResultPath());
    if (!Files.isRegularFile(path)) {
      throw new BizException(26017, "结果文件不存在");
    }
    return new FileSystemResource(path);
  }

  private void fail(AsyncTask task, String msg) {
    task.setStatus(3);
    task.setErrorMsg(msg == null ? "失败" : msg);
    task.setUpdatedAt(LocalDateTime.now());
    taskMapper.updateById(task);
  }

  private Project requireProject(Long genealogyId, Long projectId) {
    Project p = projectMapper.selectById(projectId);
    if (p == null || !genealogyId.equals(p.getGenealogyId())) {
      throw new BizException(24000, "修谱项目不存在");
    }
    return p;
  }

  private TaskItemResponse toItem(AsyncTask t) {
    String status;
    int progress;
    Integer st = t.getStatus() == null ? 0 : t.getStatus();
    if (st == 2) {
      status = "done";
      progress = 100;
    } else if (st == 3) {
      status = "failed";
      progress = 0;
    } else {
      status = "running";
      progress = st == 1 ? 50 : 10;
    }
    String downloadUrl = null;
    String finishedAt = null;
    if (st == 2) {
      downloadUrl = "/api/tasks/" + t.getId() + "/download";
      finishedAt = DateTimes.format(t.getUpdatedAt());
    }
    return TaskItemResponse.builder()
        .id(t.getId())
        .genealogyId(t.getGenealogyId())
        .projectId(t.getProjectId())
        .taskType(t.getTaskType())
        .status(status)
        .progress(progress)
        .downloadUrl(downloadUrl)
        .errorMsg(t.getErrorMsg())
        .createdAt(DateTimes.format(t.getCreatedAt()))
        .finishedAt(finishedAt)
        .build();
  }

  private Long requireUserId() {
    Long userId = UserContext.getUserId();
    if (userId == null) {
      throw new BizException(401, "未登录");
    }
    return userId;
  }
}
