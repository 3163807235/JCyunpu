package com.jcyunpu.payment;

import com.alipay.api.AlipayApiException;
import com.alipay.api.AlipayClient;
import com.alipay.api.DefaultAlipayClient;
import com.alipay.api.internal.util.AlipaySignature;
import com.alipay.api.request.AlipayTradePagePayRequest;
import com.alipay.api.response.AlipayTradePagePayResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.jcyunpu.common.exception.BizException;
import com.jcyunpu.platform.service.PlatformSettingService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 支付宝电脑网站支付（公钥模式）· 产品 v3.1.10；官方前置二维码弹窗 + 收银台兜底。
 *
 * <p>依据开放平台 page.pay：{@code qr_pay_mode=4} 嵌入商户页 iframe；完整收银台用 POST form。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AlipayPaymentClient implements PaymentClient {

  private static final String PROD_GATEWAY = "https://openapi.alipay.com/gateway.do";
  private static final String SANDBOX_GATEWAY = "https://openapi-sandbox.dl.alipaydev.com/gateway.do";
  /** 官方：可定义宽度嵌入式二维码；iframe 建议不小于设定宽度 */
  private static final int QRCODE_WIDTH = 200;

  private final PlatformSettingService platformSettingService;
  private final ObjectMapper objectMapper;

  @Override
  public AlipayPagePayResult createAlipayPagePay(
      String orderNo, String subject, BigDecimal amountYuan, String notifyUrl, String returnUrl) {
    Map<String, String> cfg = platformSettingService.resolveAlipaySecrets();
    String appId = cfg.getOrDefault("appId", "");
    String privateKey = cfg.getOrDefault("privateKey", "");
    String alipayPublicKey = cfg.getOrDefault("alipayPublicKey", "");
    if (!StringUtils.hasText(appId)
        || !StringUtils.hasText(privateKey)
        || !StringUtils.hasText(alipayPublicKey)) {
      throw new BizException(22020, "支付宝商户未配置完整（appId/私钥/支付宝公钥）");
    }
    if (!StringUtils.hasText(notifyUrl) || !notifyUrl.startsWith("http")) {
      throw new BizException(22021, "请配置 PAYMENT_PUBLIC_BASE_URL 或完整支付宝回调 URL");
    }

    String gateway = resolveGateway(cfg);
    String signType = StringUtils.hasText(cfg.get("signType")) ? cfg.get("signType") : "RSA2";
    AlipayClient client =
        new DefaultAlipayClient(gateway, appId, privateKey, "json", "UTF-8", alipayPublicKey, signType);

    String amount = amountYuan.setScale(2, RoundingMode.HALF_UP).toPlainString();
    String title = subject == null ? orderNo : subject;

    // 弹窗扫码：前置模式不设 return_url，由本站轮询入账
    String payQrUrl = pageExecute(client, orderNo, title, amount, notifyUrl, null, true, "GET");
    // 兜底：完整收银台（含账号登录），同页跳转后 return_url 回站
    String payFormHtml =
        pageExecute(client, orderNo, title, amount, notifyUrl, returnUrl, false, "POST");
    if (!StringUtils.hasText(payQrUrl) && !StringUtils.hasText(payFormHtml)) {
      throw new BizException(22022, "支付宝下单失败：空响应");
    }
    return new AlipayPagePayResult(payQrUrl, payFormHtml);
  }

  @Override
  public boolean verifyAlipayNotify(Map<String, String> params) {
    Map<String, String> cfg = platformSettingService.resolveAlipaySecrets();
    String alipayPublicKey = cfg.getOrDefault("alipayPublicKey", "");
    String signType = StringUtils.hasText(cfg.get("signType")) ? cfg.get("signType") : "RSA2";
    if (!StringUtils.hasText(alipayPublicKey)) {
      log.warn("[ALIPAY] notify verify skipped: missing public key");
      return false;
    }
    try {
      return AlipaySignature.rsaCheckV1(params, alipayPublicKey, "UTF-8", signType);
    } catch (AlipayApiException e) {
      log.warn("[ALIPAY] notify verify error: {}", e.getErrMsg());
      return false;
    }
  }

  private String pageExecute(
      AlipayClient client,
      String orderNo,
      String subject,
      String amount,
      String notifyUrl,
      String returnUrl,
      boolean qrEmbed,
      String httpMethod) {
    AlipayTradePagePayRequest req = new AlipayTradePagePayRequest();
    req.setNotifyUrl(notifyUrl);
    if (StringUtils.hasText(returnUrl)) {
      req.setReturnUrl(returnUrl);
    }
    try {
      ObjectNode biz = objectMapper.createObjectNode();
      biz.put("out_trade_no", orderNo);
      biz.put("product_code", "FAST_INSTANT_TRADE_PAY");
      biz.put("total_amount", amount);
      biz.put("subject", subject);
      if (qrEmbed) {
        biz.put("qr_pay_mode", "4");
        biz.put("qrcode_width", QRCODE_WIDTH);
      }
      req.setBizContent(objectMapper.writeValueAsString(biz));
      AlipayTradePagePayResponse rsp = client.pageExecute(req, httpMethod);
      if (rsp == null || !StringUtils.hasText(rsp.getBody())) {
        return "";
      }
      return rsp.getBody();
    } catch (Exception e) {
      log.error(
          "[ALIPAY] page pay failed orderNo={} qrEmbed={} method={}",
          orderNo,
          qrEmbed,
          httpMethod,
          e);
      throw new BizException(22022, "支付宝下单失败：" + e.getMessage());
    }
  }

  private static String resolveGateway(Map<String, String> cfg) {
    String gateway = cfg.getOrDefault("gateway", "");
    if (StringUtils.hasText(gateway)) {
      return gateway.trim();
    }
    boolean sandbox = !"false".equalsIgnoreCase(cfg.getOrDefault("sandbox", "true"));
    return sandbox ? SANDBOX_GATEWAY : PROD_GATEWAY;
  }
}
