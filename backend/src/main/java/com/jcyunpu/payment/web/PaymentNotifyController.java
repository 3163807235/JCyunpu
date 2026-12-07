package com.jcyunpu.payment.web;

import com.jcyunpu.order.service.OrderService;
import jakarta.servlet.http.HttpServletRequest;
import java.io.BufferedReader;
import java.util.HashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 支付异步回调 · OpenAPI §10；验签+幂等入账。 */
@Slf4j
@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
public class PaymentNotifyController {

  private final OrderService orderService;

  @PostMapping("/alipay/notify")
  public String alipayNotify(HttpServletRequest request) {
    Map<String, String> params = new HashMap<>();
    Map<String, String[]> raw = request.getParameterMap();
    for (Map.Entry<String, String[]> e : raw.entrySet()) {
      String[] v = e.getValue();
      params.put(e.getKey(), v == null || v.length == 0 ? "" : v[0]);
    }
    try {
      boolean ok = orderService.handleAlipayNotify(params);
      return ok ? "success" : "failure";
    } catch (Exception e) {
      log.error("[ALIPAY] notify handle error", e);
      return "failure";
    }
  }

  /**
   * 微信回调 · APIv3 成功应答 JSON。正式加密通知需 SDK 解密（尚未引入）；沙箱可用明文简化体联调入账。
   */
  @PostMapping(value = "/wechat/notify", produces = MediaType.APPLICATION_JSON_VALUE)
  public Map<String, String> wechatNotify(
      @RequestBody(required = false) String body, HttpServletRequest request) {
    String raw = body;
    if (raw == null || raw.isBlank()) {
      raw = readBody(request);
    }
    try {
      boolean ok = orderService.handleWechatNotify(raw);
      if (ok) {
        return Map.of("code", "SUCCESS", "message", "成功");
      }
      return Map.of("code", "FAIL", "message", "处理失败");
    } catch (Exception e) {
      log.error("[WECHAT] notify handle error", e);
      return Map.of("code", "FAIL", "message", "处理异常");
    }
  }

  private static String readBody(HttpServletRequest request) {
    try {
      StringBuilder sb = new StringBuilder();
      try (BufferedReader reader = request.getReader()) {
        String line;
        while ((line = reader.readLine()) != null) {
          sb.append(line);
        }
      }
      return sb.toString();
    } catch (Exception e) {
      return "";
    }
  }
}
