package com.jcyunpu.task.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jcyunpu.common.exception.BizException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/** 调用本地/侧车 Playwright pdf-worker */
@Component
public class PdfWorkerClient {

  private final ObjectMapper objectMapper;
  private final HttpClient httpClient;
  private final String baseUrl;

  public PdfWorkerClient(
      ObjectMapper objectMapper, @Value("${jcyunpu.pdf-worker.url:}") String baseUrl) {
    this.objectMapper = objectMapper;
    this.baseUrl = baseUrl == null ? "" : baseUrl.trim();
    this.httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
  }

  public boolean isConfigured() {
    return StringUtils.hasText(baseUrl);
  }

  public byte[] render(
      List<String> pages, String watermark, Integer pageWidthPx, Integer pageHeightPx) {
    if (!isConfigured()) {
      throw new BizException(26018, "未配置 PDF Worker（PDF_WORKER_URL）");
    }
    try {
      Map<String, Object> body = new HashMap<>();
      body.put("pages", pages);
      if (StringUtils.hasText(watermark)) {
        body.put("watermark", watermark);
      }
      if (pageWidthPx != null) {
        body.put("pageWidthPx", pageWidthPx);
      }
      if (pageHeightPx != null) {
        body.put("pageHeightPx", pageHeightPx);
      }
      byte[] json = objectMapper.writeValueAsBytes(body);
      String url = baseUrl.replaceAll("/$", "") + "/render";
      HttpRequest req =
          HttpRequest.newBuilder(URI.create(url))
              .timeout(Duration.ofMinutes(8))
              .header("Content-Type", "application/json")
              .POST(HttpRequest.BodyPublishers.ofByteArray(json))
              .build();
      HttpResponse<byte[]> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofByteArray());
      if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
        String msg = new String(resp.body() == null ? new byte[0] : resp.body());
        throw new BizException(26019, "PDF Worker 失败: " + truncate(msg, 200));
      }
      byte[] pdf = resp.body();
      if (pdf == null || pdf.length < 5 || pdf[0] != '%' || pdf[1] != 'P') {
        throw new BizException(26019, "PDF Worker 返回非 PDF");
      }
      return pdf;
    } catch (BizException e) {
      throw e;
    } catch (Exception e) {
      throw new BizException(26019, "无法连接 PDF Worker，请先启动 pdf-worker（端口 3091）");
    }
  }

  private static String truncate(String s, int n) {
    if (s == null) return "";
    return s.length() <= n ? s : s.substring(0, n);
  }
}
