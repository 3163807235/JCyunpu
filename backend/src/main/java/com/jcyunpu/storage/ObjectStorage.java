package com.jcyunpu.storage;

import java.io.InputStream;
import java.util.Map;

/** 对象存储：预签名上传 / 下载 / 删除 */
public interface ObjectStorage {

  /** 确保存储桶或本地根目录可用 */
  void ensureReady();

  /**
   * 生成上传凭证。
   *
   * @param objectKey 对象键
   * @param contentType MIME
   * @param ttlSeconds 有效期
   * @return uploadUrl + 可选 headers；local 模式 uploadUrl 指向本服务 PUT 入口
   */
  UploadCredential createUploadCredential(String objectKey, String contentType, int ttlSeconds);

  /** 生成限时下载/预览 URL（local 模式为鉴权下载入口） */
  String createDownloadUrl(String objectKey, int ttlSeconds);

  void putObject(String objectKey, InputStream in, long size, String contentType);

  void deleteObject(String objectKey);

  boolean exists(String objectKey);

  record UploadCredential(String uploadUrl, String objectKey, int expiresIn, Map<String, String> headers) {}
}
