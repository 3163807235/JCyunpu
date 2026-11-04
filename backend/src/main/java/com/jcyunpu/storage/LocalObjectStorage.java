package com.jcyunpu.storage;

import com.jcyunpu.common.config.JcyunpuProperties;
import com.jcyunpu.common.exception.BizException;
import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@ConditionalOnProperty(name = "jcyunpu.storage.type", havingValue = "local", matchIfMissing = true)
@RequiredArgsConstructor
public class LocalObjectStorage implements ObjectStorage {

  private final JcyunpuProperties properties;
  private final UploadTicketStore ticketStore;
  private Path root;

  @PostConstruct
  void init() {
    ensureReady();
  }

  @Override
  public void ensureReady() {
    try {
      root = Path.of(properties.getStorage().getLocalRoot()).toAbsolutePath().normalize();
      Files.createDirectories(root);
      log.info("[storage-local] root={}", root);
    } catch (IOException e) {
      throw new BizException(25000, "本地对象存储目录不可用");
    }
  }

  @Override
  public UploadCredential createUploadCredential(String objectKey, String contentType, int ttlSeconds) {
    // local：由 AttachmentService 先发 ticket，再拼 uploadUrl；此处仅占位
    return new UploadCredential("", objectKey, ttlSeconds, Map.of("Content-Type", contentType));
  }

  /** 供 AttachmentService 绑定 ticket 后拼出本服务上传地址 */
  public UploadCredential credentialWithTicket(
      Long genealogyId, String objectKey, String contentType, long maxBytes, Long userId, int ttlSeconds) {
    UploadTicketStore.Ticket ticket =
        ticketStore.issue(genealogyId, userId, objectKey, contentType, maxBytes, ttlSeconds);
    String url =
        "/api/genealogy/"
            + genealogyId
            + "/attachments/upload-bytes?ticket="
            + ticket.ticketId();
    return new UploadCredential(
        url, objectKey, ttlSeconds, Map.of("Content-Type", contentType == null ? "application/octet-stream" : contentType));
  }

  @Override
  public String createDownloadUrl(String objectKey, int ttlSeconds) {
    // 由业务层拼 /attachments/{id}/download；此处返回 objectKey 标记
    return "local://" + objectKey;
  }

  @Override
  public void putObject(String objectKey, InputStream in, long size, String contentType) {
    Path target = resolve(objectKey);
    try {
      Files.createDirectories(target.getParent());
      Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
    } catch (IOException e) {
      throw new BizException(25001, "本地写入对象失败");
    }
  }

  @Override
  public void deleteObject(String objectKey) {
    try {
      Files.deleteIfExists(resolve(objectKey));
    } catch (IOException e) {
      log.warn("[storage-local] delete failed key={}", objectKey, e);
    }
  }

  @Override
  public boolean exists(String objectKey) {
    return Files.isRegularFile(resolve(objectKey));
  }

  public Path resolve(String objectKey) {
    Path p = root.resolve(objectKey).normalize();
    if (!p.startsWith(root)) {
      throw new BizException(25002, "非法对象路径");
    }
    return p;
  }
}
