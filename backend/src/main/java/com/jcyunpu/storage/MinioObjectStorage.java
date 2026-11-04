package com.jcyunpu.storage;

import com.jcyunpu.common.config.JcyunpuProperties;
import com.jcyunpu.common.exception.BizException;
import io.minio.BucketExistsArgs;
import io.minio.GetPresignedObjectUrlArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import io.minio.StatObjectArgs;
import io.minio.http.Method;
import jakarta.annotation.PostConstruct;
import java.io.InputStream;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@ConditionalOnProperty(name = "jcyunpu.storage.type", havingValue = "minio")
public class MinioObjectStorage implements ObjectStorage {

  private final JcyunpuProperties.Storage.Minio cfg;
  private MinioClient client;
  private String bucket;

  public MinioObjectStorage(JcyunpuProperties properties) {
    this.cfg = properties.getStorage().getMinio();
  }

  @PostConstruct
  void init() {
    client =
        MinioClient.builder()
            .endpoint(cfg.getEndpoint())
            .credentials(cfg.getAccessKey(), cfg.getSecretKey())
            .build();
    bucket = cfg.getBucket();
    ensureReady();
  }

  @Override
  public void ensureReady() {
    try {
      boolean exists =
          client.bucketExists(BucketExistsArgs.builder().bucket(bucket).build());
      if (!exists) {
        client.makeBucket(MakeBucketArgs.builder().bucket(bucket).build());
      }
      log.info("[storage-minio] ready endpoint={} bucket={}", cfg.getEndpoint(), bucket);
    } catch (Exception e) {
      throw new BizException(25010, "MinIO 不可用：" + e.getMessage());
    }
  }

  @Override
  public UploadCredential createUploadCredential(String objectKey, String contentType, int ttlSeconds) {
    try {
      String url =
          client.getPresignedObjectUrl(
              GetPresignedObjectUrlArgs.builder()
                  .method(Method.PUT)
                  .bucket(bucket)
                  .object(objectKey)
                  .expiry(ttlSeconds, TimeUnit.SECONDS)
                  .build());
      return new UploadCredential(
          url,
          objectKey,
          ttlSeconds,
          Map.of("Content-Type", contentType == null ? "application/octet-stream" : contentType));
    } catch (Exception e) {
      throw new BizException(25011, "生成上传预签名失败");
    }
  }

  @Override
  public String createDownloadUrl(String objectKey, int ttlSeconds) {
    try {
      return client.getPresignedObjectUrl(
          GetPresignedObjectUrlArgs.builder()
              .method(Method.GET)
              .bucket(bucket)
              .object(objectKey)
              .expiry(ttlSeconds, TimeUnit.SECONDS)
              .build());
    } catch (Exception e) {
      throw new BizException(25012, "生成下载预签名失败");
    }
  }

  @Override
  public void putObject(String objectKey, InputStream in, long size, String contentType) {
    try {
      client.putObject(
          PutObjectArgs.builder()
              .bucket(bucket)
              .object(objectKey)
              .stream(in, size, -1)
              .contentType(contentType == null ? "application/octet-stream" : contentType)
              .build());
    } catch (Exception e) {
      throw new BizException(25013, "MinIO 上传失败");
    }
  }

  @Override
  public void deleteObject(String objectKey) {
    try {
      client.removeObject(RemoveObjectArgs.builder().bucket(bucket).object(objectKey).build());
    } catch (Exception e) {
      log.warn("[storage-minio] delete failed key={}", objectKey, e);
    }
  }

  @Override
  public boolean exists(String objectKey) {
    try {
      client.statObject(StatObjectArgs.builder().bucket(bucket).object(objectKey).build());
      return true;
    } catch (Exception e) {
      return false;
    }
  }
}
