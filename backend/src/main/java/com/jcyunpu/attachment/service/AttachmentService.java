package com.jcyunpu.attachment.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.jcyunpu.attachment.dto.AttachmentItemResponse;
import com.jcyunpu.attachment.dto.ConfirmAttachmentRequest;
import com.jcyunpu.attachment.dto.UploadTokenRequest;
import com.jcyunpu.attachment.dto.UploadTokenResponse;
import com.jcyunpu.attachment.entity.Attachment;
import com.jcyunpu.attachment.mapper.AttachmentMapper;
import com.jcyunpu.common.api.PageResult;
import com.jcyunpu.common.config.JcyunpuProperties;
import com.jcyunpu.common.context.UserContext;
import com.jcyunpu.common.exception.BizException;
import com.jcyunpu.common.util.DateTimes;
import com.jcyunpu.genealogy.entity.Genealogy;
import com.jcyunpu.genealogy.service.GenealogyAccessService;
import com.jcyunpu.quota.service.QuotaService;
import com.jcyunpu.storage.LocalObjectStorage;
import com.jcyunpu.storage.ObjectStorage;
import com.jcyunpu.storage.UploadTicketStore;
import com.jcyunpu.user.entity.UserAccount;
import com.jcyunpu.user.mapper.UserAccountMapper;
import java.io.InputStream;
import java.nio.file.Files;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class AttachmentService {

  public static final long MAX_BYTES = 10L * 1024 * 1024;
  private static final int UPLOAD_TTL = 600;
  private static final Set<String> TYPES =
      Set.of(
          "person_photo",
          "old_scan",
          "tablet",
          "tomb_map",
          "document",
          "family_album",
          "other");

  private final AttachmentMapper attachmentMapper;
  private final GenealogyAccessService accessService;
  private final QuotaService quotaService;
  private final ObjectStorage objectStorage;
  private final ObjectProvider<LocalObjectStorage> localStorage;
  private final UploadTicketStore ticketStore;
  private final UserAccountMapper userMapper;
  private final JcyunpuProperties properties;

  public UploadTokenResponse createUploadToken(Long genealogyId, UploadTokenRequest req) {
    Long userId = requireUserId();
    Genealogy g = accessService.requireActiveWritable(genealogyId, userId);
    validateUploadMeta(req.getFileName(), req.getFileSize(), req.getAttachmentType());
    quotaService.assertStorageAvailable(g.getTenantId(), req.getFileSize());

    String ext = extOf(req.getFileName());
    String objectKey =
        "g/"
            + genealogyId
            + "/"
            + LocalDateTime.now().getYear()
            + "/"
            + UUID.randomUUID().toString().replace("-", "")
            + (StringUtils.hasText(ext) ? "." + ext : "");
    String mime =
        StringUtils.hasText(req.getMimeType()) ? req.getMimeType() : "application/octet-stream";

    ObjectStorage.UploadCredential cred;
    if (isLocal()) {
      LocalObjectStorage local =
          localStorage.getIfAvailable() != null
              ? localStorage.getIfAvailable()
              : (LocalObjectStorage) objectStorage;
      cred =
          local.credentialWithTicket(
              genealogyId, objectKey, mime, req.getFileSize(), userId, UPLOAD_TTL);
    } else {
      cred = objectStorage.createUploadCredential(objectKey, mime, UPLOAD_TTL);
    }
    return UploadTokenResponse.builder()
        .uploadUrl(cred.uploadUrl())
        .objectKey(cred.objectKey())
        .expiresIn(cred.expiresIn())
        .headers(cred.headers())
        .method("PUT")
        .build();
  }

  /** local：票据上传二进制 */
  @Transactional
  public void uploadBytes(Long genealogyId, String ticketId, InputStream in, long contentLength) {
    Long userId = requireUserId();
    accessService.requireActiveWritable(genealogyId, userId);
    UploadTicketStore.Ticket ticket =
        ticketStore
            .consume(ticketId)
            .orElseThrow(() -> new BizException(25020, "上传凭证无效或已过期"));
    if (!genealogyId.equals(ticket.genealogyId()) || !userId.equals(ticket.userId())) {
      throw new BizException(25021, "上传凭证与当前用户不匹配");
    }
    if (contentLength > ticket.maxBytes() || contentLength > MAX_BYTES) {
      throw new BizException(25022, "文件超出允许大小");
    }
    LocalObjectStorage local =
        localStorage.getIfAvailable() != null
            ? localStorage.getIfAvailable()
            : (LocalObjectStorage) objectStorage;
    local.putObject(ticket.objectKey(), in, contentLength, ticket.contentType());
  }

  @Transactional
  public AttachmentItemResponse confirm(Long genealogyId, ConfirmAttachmentRequest req) {
    Long userId = requireUserId();
    Genealogy g = accessService.requireActiveWritable(genealogyId, userId);
    validateUploadMeta(req.getFileName(), req.getFileSize(), req.getAttachmentType());
    if (!StringUtils.hasText(req.getObjectKey()) || !req.getObjectKey().startsWith("g/" + genealogyId + "/")) {
      throw new BizException(25023, "对象路径非法");
    }
    if (!objectStorage.exists(req.getObjectKey())) {
      throw new BizException(25024, "请先完成文件上传");
    }

    quotaService.consumeStorage(g.getTenantId(), genealogyId, userId, req.getFileSize());

    String ext =
        StringUtils.hasText(req.getFileExt())
            ? req.getFileExt().replace(".", "").toLowerCase(Locale.ROOT)
            : extOf(req.getFileName());
    LocalDateTime now = LocalDateTime.now();
    Attachment a = new Attachment();
    a.setGenealogyId(genealogyId);
    a.setProjectId(req.getProjectId());
    a.setFileName(req.getFileName().trim());
    a.setFileType(inferFileType(ext, req.getMimeType()));
    a.setFileExt(ext);
    a.setFileSize(req.getFileSize());
    a.setStoragePath(req.getObjectKey());
    a.setThumbnailPath(req.getThumbnailPath());
    a.setAttachmentType(req.getAttachmentType().trim());
    a.setBindPersonId(req.getBindPersonId());
    a.setUploadUserId(userId);
    a.setCreatedAt(now);
    a.setUpdatedAt(now);
    a.setDeletedFlag(0);
    attachmentMapper.insert(a);
    return toItem(a, true);
  }

  public PageResult<AttachmentItemResponse> list(
      Long genealogyId,
      long current,
      long size,
      String keyword,
      String attachmentType,
      String fileType,
      String scope) {
    Long userId = requireUserId();
    accessService.requireAccess(accessService.requireActive(genealogyId), userId);
    boolean trash = "trash".equalsIgnoreCase(scope);
    LambdaQueryWrapper<Attachment> q =
        new LambdaQueryWrapper<Attachment>()
            .eq(Attachment::getGenealogyId, genealogyId)
            .eq(Attachment::getDeletedFlag, trash ? 1 : 0)
            .orderByDesc(Attachment::getId);
    if (trash) {
      q.isNull(Attachment::getPurgedAt);
    }
    if (StringUtils.hasText(attachmentType)) {
      q.eq(Attachment::getAttachmentType, attachmentType.trim());
    }
    if (StringUtils.hasText(fileType)) {
      q.eq(Attachment::getFileType, fileType.trim());
    }
    if (StringUtils.hasText(keyword)) {
      q.like(Attachment::getFileName, keyword.trim());
    }
    List<Attachment> all = attachmentMapper.selectList(q);
    long total = all.size();
    long from = Math.max(0, (current - 1) * size);
    List<AttachmentItemResponse> page =
        all.stream().skip(from).limit(size).map(a -> toItem(a, true)).toList();
    return new PageResult<>(current, size, total, page);
  }

  public AttachmentItemResponse detail(Long genealogyId, Long attachmentId) {
    Long userId = requireUserId();
    accessService.requireAccess(accessService.requireActive(genealogyId), userId);
    return toItem(requireAttachment(genealogyId, attachmentId, null), true);
  }

  @Transactional
  public void softDelete(Long genealogyId, Long attachmentId) {
    Long userId = requireUserId();
    accessService.requireActiveWritable(genealogyId, userId);
    Attachment a = requireAttachment(genealogyId, attachmentId, false);
    LocalDateTime now = LocalDateTime.now();
    int n =
        attachmentMapper.update(
            null,
            new LambdaUpdateWrapper<Attachment>()
                .eq(Attachment::getId, a.getId())
                .eq(Attachment::getGenealogyId, genealogyId)
                .set(Attachment::getDeletedFlag, 1)
                .set(Attachment::getDeletedAt, now)
                .set(Attachment::getUpdatedAt, now));
    if (n != 1) {
      throw new BizException(25032, "删除附件失败，请重试");
    }
    // 回收站仍占额度，不释放
  }

  @Transactional
  public void restore(Long genealogyId, Long attachmentId) {
    Long userId = requireUserId();
    accessService.requireActiveWritable(genealogyId, userId);
    Attachment a = requireAttachment(genealogyId, attachmentId, true);
    if (a.getPurgedAt() != null) {
      throw new BizException(25031, "附件已期满软删除，不可恢复");
    }
    LocalDateTime now = LocalDateTime.now();
    int n =
        attachmentMapper.update(
            null,
            new LambdaUpdateWrapper<Attachment>()
                .eq(Attachment::getId, a.getId())
                .eq(Attachment::getGenealogyId, genealogyId)
                .isNull(Attachment::getPurgedAt)
                .set(Attachment::getDeletedFlag, 0)
                .set(Attachment::getDeletedAt, null)
                .set(Attachment::getUpdatedAt, now));
    if (n != 1) {
      throw new BizException(25031, "恢复附件失败，请重试");
    }
  }

  @Transactional
  public void purge(Long genealogyId, Long attachmentId) {
    Long userId = requireUserId();
    Genealogy g = accessService.requireActiveWritable(genealogyId, userId);
    Attachment a = requireAttachment(genealogyId, attachmentId, true);
    if (a.getPurgedAt() == null) {
      if (a.getStoragePath() != null) {
        objectStorage.deleteObject(a.getStoragePath());
      }
      quotaService.releaseStorage(
          g.getTenantId(), genealogyId, userId, a.getFileSize() == null ? 0 : a.getFileSize());
    }
    attachmentMapper.delete(
        new LambdaQueryWrapper<Attachment>()
            .eq(Attachment::getId, a.getId())
            .eq(Attachment::getGenealogyId, genealogyId));
  }

  public Resource openLocalFile(Long genealogyId, Long attachmentId) {
    Long userId = requireUserId();
    accessService.requireAccess(accessService.requireActive(genealogyId), userId);
    Attachment a = requireAttachment(genealogyId, attachmentId, null);
    if (!isLocal()) {
      throw new BizException(25025, "请使用 downloadUrl 下载");
    }
    LocalObjectStorage local =
        localStorage.getIfAvailable() != null
            ? localStorage.getIfAvailable()
            : (LocalObjectStorage) objectStorage;
    var path = local.resolve(a.getStoragePath());
    if (!Files.isRegularFile(path)) {
      throw new BizException(25026, "文件不存在");
    }
    return new FileSystemResource(path);
  }

  public long countActive(Long genealogyId) {
    Long c =
        attachmentMapper.selectCount(
            new LambdaQueryWrapper<Attachment>()
                .eq(Attachment::getGenealogyId, genealogyId)
                .eq(Attachment::getDeletedFlag, 0));
    return c == null ? 0 : c;
  }

  private Attachment requireAttachment(Long genealogyId, Long id, Boolean trash) {
    Attachment a = attachmentMapper.selectById(id);
    if (a == null || !genealogyId.equals(a.getGenealogyId())) {
      throw new BizException(25030, "附件不存在");
    }
    if (trash != null) {
      boolean isTrash =
          a.getDeletedFlag() != null && a.getDeletedFlag() == 1 && a.getPurgedAt() == null;
      if (trash && !isTrash) {
        throw new BizException(25031, "附件不在回收站");
      }
      if (!trash && a.getDeletedFlag() != null && a.getDeletedFlag() == 1) {
        throw new BizException(25032, "附件已在回收站");
      }
    }
    return a;
  }

  private AttachmentItemResponse toItem(Attachment a, boolean withUrl) {
    String downloadUrl = null;
    if (withUrl && (a.getDeletedFlag() == null || a.getDeletedFlag() == 0)) {
      if (isLocal()) {
        downloadUrl =
            "/api/genealogy/" + a.getGenealogyId() + "/attachments/" + a.getId() + "/download";
      } else {
        try {
          downloadUrl = objectStorage.createDownloadUrl(a.getStoragePath(), 3600);
        } catch (Exception ignored) {
          downloadUrl = null;
        }
      }
    }
    String uploaderName = null;
    if (a.getUploadUserId() != null) {
      UserAccount u = userMapper.selectById(a.getUploadUserId());
      if (u != null) {
        uploaderName = StringUtils.hasText(u.getNickname()) ? u.getNickname() : u.getPhone();
      }
    }
    return AttachmentItemResponse.builder()
        .id(a.getId())
        .genealogyId(a.getGenealogyId())
        .projectId(a.getProjectId())
        .fileName(a.getFileName())
        .fileType(a.getFileType())
        .fileExt(a.getFileExt())
        .fileSize(a.getFileSize())
        .storagePath(a.getStoragePath())
        .thumbnailPath(a.getThumbnailPath())
        .attachmentType(a.getAttachmentType())
        .bindPersonId(a.getBindPersonId())
        .uploadUserId(a.getUploadUserId())
        .uploaderName(uploaderName)
        .downloadUrl(downloadUrl)
        .createdAt(DateTimes.format(a.getCreatedAt()))
        .updatedAt(DateTimes.format(a.getUpdatedAt()))
        .deletedAt(DateTimes.format(a.getDeletedAt()))
        .build();
  }

  private void validateUploadMeta(String fileName, Long fileSize, String attachmentType) {
    if (!StringUtils.hasText(fileName)) {
      throw new BizException(25033, "文件名不能为空");
    }
    if (fileSize == null || fileSize <= 0) {
      throw new BizException(25034, "文件无效");
    }
    if (fileSize > MAX_BYTES) {
      throw new BizException(25035, "单文件不能超过 10MB");
    }
    if (!StringUtils.hasText(attachmentType) || !TYPES.contains(attachmentType.trim())) {
      throw new BizException(25036, "附件类型无效");
    }
  }

  private boolean isLocal() {
    return !"minio".equalsIgnoreCase(properties.getStorage().getType());
  }

  private static String extOf(String fileName) {
    if (!StringUtils.hasText(fileName) || !fileName.contains(".")) {
      return "";
    }
    return fileName.substring(fileName.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
  }

  private static String inferFileType(String ext, String mime) {
    String e = ext == null ? "" : ext.toLowerCase(Locale.ROOT);
    String m = mime == null ? "" : mime.toLowerCase(Locale.ROOT);
    if (m.startsWith("image/") || Set.of("jpg", "jpeg", "png", "gif", "webp", "bmp").contains(e)) {
      return "image";
    }
    if ("application/pdf".equals(m) || "pdf".equals(e)) return "pdf";
    if (Set.of("doc", "docx", "xls", "xlsx", "txt", "csv").contains(e)) return "doc";
    if (Set.of("tif", "tiff").contains(e)) return "scan";
    return "other";
  }

  private Long requireUserId() {
    Long id = UserContext.getUserId();
    if (id == null) {
      throw new BizException(401, "未登录");
    }
    return id;
  }
}
