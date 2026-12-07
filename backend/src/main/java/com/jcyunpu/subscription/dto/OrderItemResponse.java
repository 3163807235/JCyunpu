package com.jcyunpu.subscription.dto;

import java.util.Map;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class OrderItemResponse {
  private Long id;
  private String orderNo;
  private String productType;
  private String productName;
  private Double amount;
  private String paymentMethod;
  private Integer paymentStatus;
  private String paidAt;
  private String createdAt;
  private Map<String, Integer> grantedQuota;
  /**
   * 非 Mock 支付宝：电脑网站支付前置二维码 URL（qr_pay_mode=4），前端 iframe 嵌入弹窗。
   */
  private String payQrUrl;
  /** 非 Mock 支付宝：完整收银台 form HTML，无法扫码时同页跳转兜底 */
  private String payFormHtml;
  /** 是否为 Mock 即时入账 */
  private Boolean mockPaid;
}
