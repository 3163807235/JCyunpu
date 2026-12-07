package com.jcyunpu.payment;

import java.math.BigDecimal;
import java.util.Map;

/** 支付渠道抽象 · 架构 §5.3；业务只依赖本接口。 */
public interface PaymentClient {

  /**
   * 支付宝电脑网站支付：返回弹窗二维码 URL（qr_pay_mode=4）与完整收银台 form 兜底。
   *
   * @param returnUrl 仅用于完整收银台回跳；前置二维码模式不设置 return_url
   */
  AlipayPagePayResult createAlipayPagePay(
      String orderNo, String subject, BigDecimal amountYuan, String notifyUrl, String returnUrl);

  /** 验签异步通知；通过返回 true。 */
  boolean verifyAlipayNotify(Map<String, String> params);
}
