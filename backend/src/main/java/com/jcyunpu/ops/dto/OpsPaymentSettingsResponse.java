package com.jcyunpu.ops.dto;

import lombok.Builder;
import lombok.Data;

/** 支付商户配置（密钥脱敏）· OpenAPI GET /api/ops/settings/payment */
@Data
@Builder
public class OpsPaymentSettingsResponse {
  private Boolean mockEnabled;
  private Boolean wechatEnabled;
  private Boolean alipayEnabled;
  private Wechat wechat;
  private Alipay alipay;
  private String updatedAt;

  @Data
  @Builder
  public static class Wechat {
    private String mchId;
    private String appId;
    private String serialNo;
    private String notifyUrl;
    private Boolean sandbox;
    private SecretField apiV3Key;
    private SecretField privateKey;
    private SecretField platformCert;
  }

  @Data
  @Builder
  public static class Alipay {
    private String appId;
    private String signType;
    private String gateway;
    private String notifyUrl;
    private Boolean sandbox;
    private SecretField privateKey;
    private SecretField alipayPublicKey;
  }

  @Data
  @Builder
  public static class SecretField {
    private boolean configured;
    private String masked;
  }
}
