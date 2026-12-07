package com.jcyunpu.ops.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 空密钥字段=保持原值 · 产品 v3.1.10 */
@Data
public class UpdateOpsPaymentSettingsRequest {
  private Boolean mockEnabled;
  private Boolean wechatEnabled;
  private Boolean alipayEnabled;

  @Valid private Wechat wechat;
  @Valid private Alipay alipay;

  @Data
  public static class Wechat {
    @Size(max = 64)
    private String mchId;

    @Size(max = 64)
    private String appId;

    @Size(max = 128)
    private String serialNo;

    @Size(max = 512)
    private String notifyUrl;

    private Boolean sandbox;

    /** 空或不传=保持原值 */
    private String apiV3Key;

    private String privateKey;
    private String platformCert;
  }

  @Data
  public static class Alipay {
    @Size(max = 64)
    private String appId;

    @Size(max = 16)
    private String signType;

    @Size(max = 256)
    private String gateway;

    @Size(max = 512)
    private String notifyUrl;

    private Boolean sandbox;
    private String privateKey;
    private String alipayPublicKey;
  }
}
