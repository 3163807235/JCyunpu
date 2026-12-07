package com.jcyunpu.platform.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jcyunpu.audit.entity.OperationLog;
import com.jcyunpu.audit.mapper.OperationLogMapper;
import com.jcyunpu.common.config.JcyunpuProperties;
import com.jcyunpu.common.exception.BizException;
import com.jcyunpu.common.util.DateTimes;
import com.jcyunpu.ops.dto.OpsPaymentSettingsResponse;
import com.jcyunpu.ops.dto.OpsSettingsResponse;
import com.jcyunpu.ops.dto.UpdateOpsPaymentSettingsRequest;
import com.jcyunpu.ops.dto.UpdateOpsSettingsRequest;
import com.jcyunpu.ops.support.AdminGuard;
import com.jcyunpu.platform.rbac.OpsPermissions;
import com.jcyunpu.platform.crypto.SettingSecretCipher;
import com.jcyunpu.platform.entity.PlatformSetting;
import com.jcyunpu.platform.mapper.PlatformSettingMapper;
import com.jcyunpu.user.entity.UserAccount;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 平台参数 · 产品 §2.3 Tab5 / v3.1.10；库内配置优先于环境变量。
 */
@Service
@RequiredArgsConstructor
public class PlatformSettingService {

  public static final String KEY_BASIC = "platform.basic";
  public static final String KEY_PAYMENT_RUNTIME = "payment.runtime";
  public static final String KEY_PAYMENT_WECHAT = "payment.wechat";
  public static final String KEY_PAYMENT_ALIPAY = "payment.alipay";

  private static final List<String> WECHAT_SECRET_FIELDS =
      List.of("apiV3Key", "privateKey", "platformCert");
  private static final List<String> ALIPAY_SECRET_FIELDS = List.of("privateKey", "alipayPublicKey");

  private final PlatformSettingMapper platformSettingMapper;
  private final SettingSecretCipher cipher;
  private final AdminGuard adminGuard;
  private final OperationLogMapper operationLogMapper;
  private final ObjectMapper objectMapper;
  private final JcyunpuProperties properties;

  @Value("${spring.profiles.active:local}")
  private String activeProfile;

  private final AtomicReference<Boolean> mockCache = new AtomicReference<>();

  public OpsSettingsResponse getSettings() {
    adminGuard.requirePermission(OpsPermissions.SETTINGS_VIEW);
    Map<String, Object> basic = readMap(KEY_BASIC);
    PlatformSetting row = find(KEY_BASIC);
    return OpsSettingsResponse.builder()
        .platformName(str(basic, "platformName", "家传云谱"))
        .registerEnabled(bool(basic, "registerEnabled", true))
        .trialPersonQuota(intVal(basic, "trialPersonQuota", 100))
        .defaultStorageMb(intVal(basic, "defaultStorageMb", 512))
        .updatedAt(row == null ? null : DateTimes.format(row.getUpdatedAt()))
        .build();
  }

  @Transactional
  public OpsSettingsResponse updateSettings(
      UpdateOpsSettingsRequest req, String ip, String ua) {
    UserAccount admin = adminGuard.requirePermission(OpsPermissions.SETTINGS_EDIT);
    Map<String, Object> basic = new LinkedHashMap<>(readMap(KEY_BASIC));
    List<String> changed = new ArrayList<>();
    putIfPresent(basic, "platformName", req.getPlatformName(), changed);
    putIfPresent(basic, "registerEnabled", req.getRegisterEnabled(), changed);
    putIfPresent(basic, "trialPersonQuota", req.getTrialPersonQuota(), changed);
    putIfPresent(basic, "defaultStorageMb", req.getDefaultStorageMb(), changed);
    if (changed.isEmpty()) {
      return getSettings();
    }
    upsert(KEY_BASIC, basic, admin.getId());
    writeAdminLog(
        admin,
        "settings.update",
        "platform_setting",
        null,
        "更新平台基础参数：" + String.join(",", changed),
        Map.of("fields", changed),
        ip,
        ua);
    return getSettings();
  }

  public OpsPaymentSettingsResponse getPaymentSettings() {
    adminGuard.requirePermission(OpsPermissions.SETTINGS_PAYMENT);
    return toPaymentResponse();
  }

  @Transactional
  public OpsPaymentSettingsResponse updatePaymentSettings(
      UpdateOpsPaymentSettingsRequest req, String ip, String ua) {
    UserAccount admin = adminGuard.requirePermission(OpsPermissions.SETTINGS_PAYMENT);
    List<String> changed = new ArrayList<>();

    Map<String, Object> runtime = new LinkedHashMap<>(readMap(KEY_PAYMENT_RUNTIME));
    Boolean mock = req.getMockEnabled();
    if (mock != null) {
      if (Boolean.TRUE.equals(mock) && isProdLike()) {
        throw new BizException(40301, "生产/预发环境禁止开启支付 Mock");
      }
      putIfPresent(runtime, "mockEnabled", mock, changed, "mockEnabled");
    }
    putIfPresent(runtime, "wechatEnabled", req.getWechatEnabled(), changed, "wechatEnabled");
    putIfPresent(runtime, "alipayEnabled", req.getAlipayEnabled(), changed, "alipayEnabled");
    if (req.getMockEnabled() != null
        || req.getWechatEnabled() != null
        || req.getAlipayEnabled() != null) {
      upsert(KEY_PAYMENT_RUNTIME, runtime, admin.getId());
    }

    if (req.getWechat() != null) {
      Map<String, Object> wechat = new LinkedHashMap<>(readMap(KEY_PAYMENT_WECHAT));
      UpdateOpsPaymentSettingsRequest.Wechat w = req.getWechat();
      putPlain(wechat, "mchId", w.getMchId(), changed, "wechat.mchId");
      putPlain(wechat, "appId", w.getAppId(), changed, "wechat.appId");
      putPlain(wechat, "serialNo", w.getSerialNo(), changed, "wechat.serialNo");
      putAbsoluteUrl(wechat, "notifyUrl", w.getNotifyUrl(), changed, "wechat.notifyUrl");
      putIfPresent(wechat, "sandbox", w.getSandbox(), changed, "wechat.sandbox");
      putSecret(wechat, "apiV3Key", w.getApiV3Key(), changed, "wechat.apiV3Key");
      putSecret(wechat, "privateKey", w.getPrivateKey(), changed, "wechat.privateKey");
      putSecret(wechat, "platformCert", w.getPlatformCert(), changed, "wechat.platformCert");
      upsert(KEY_PAYMENT_WECHAT, wechat, admin.getId());
    }

    if (req.getAlipay() != null) {
      Map<String, Object> alipay = new LinkedHashMap<>(readMap(KEY_PAYMENT_ALIPAY));
      UpdateOpsPaymentSettingsRequest.Alipay a = req.getAlipay();
      putPlain(alipay, "appId", a.getAppId(), changed, "alipay.appId");
      putPlain(alipay, "signType", a.getSignType(), changed, "alipay.signType");
      putPlain(alipay, "gateway", a.getGateway(), changed, "alipay.gateway");
      putAbsoluteUrl(alipay, "notifyUrl", a.getNotifyUrl(), changed, "alipay.notifyUrl");
      putIfPresent(alipay, "sandbox", a.getSandbox(), changed, "alipay.sandbox");
      putSecret(alipay, "privateKey", a.getPrivateKey(), changed, "alipay.privateKey");
      putSecret(alipay, "alipayPublicKey", a.getAlipayPublicKey(), changed, "alipay.alipayPublicKey");
      upsert(KEY_PAYMENT_ALIPAY, alipay, admin.getId());
    }

    mockCache.set(null);
    if (!changed.isEmpty()) {
      writeAdminLog(
          admin,
          "settings.payment.update",
          "platform_setting",
          null,
          "更新支付商户配置：" + String.join(",", changed),
          Map.of("fields", changed),
          ip,
          ua);
    }
    return toPaymentResponse();
  }

  /** 下单结算：库内 mock 开关优先于环境变量 */
  public boolean isPaymentMockEnabled() {
    Boolean cached = mockCache.get();
    if (cached != null) {
      return cached;
    }
    Map<String, Object> runtime = readMap(KEY_PAYMENT_RUNTIME);
    boolean enabled;
    if (runtime.containsKey("mockEnabled")) {
      enabled = bool(runtime, "mockEnabled", properties.getPayment().isMockEnabled());
    } else {
      enabled = properties.getPayment().isMockEnabled();
    }
    if (enabled && isProdLike()) {
      enabled = false;
    }
    mockCache.set(enabled);
    return enabled;
  }

  public boolean isAlipayEnabled() {
    Map<String, Object> runtime = readMap(KEY_PAYMENT_RUNTIME);
    return bool(runtime, "alipayEnabled", true);
  }

  public boolean isWechatEnabled() {
    Map<String, Object> runtime = readMap(KEY_PAYMENT_RUNTIME);
    return bool(runtime, "wechatEnabled", true);
  }

  /**
   * 支付宝异步通知绝对地址：库内完整 http(s) 优先，否则 {@code PAYMENT_PUBLIC_BASE_URL} + 路径。
   */
  public String resolveAlipayNotifyUrl() {
    Map<String, String> cfg = resolveAlipaySecrets();
    String configured = cfg.getOrDefault("notifyUrl", "");
    if (StringUtils.hasText(configured) && configured.startsWith("http")) {
      return configured.trim();
    }
    String base = properties.getPayment().getPublicBaseUrl();
    if (!StringUtils.hasText(base)) {
      throw new BizException(22021, "请配置 PAYMENT_PUBLIC_BASE_URL（云服务器公网 API 根地址）");
    }
    String path =
        StringUtils.hasText(configured) && configured.startsWith("/")
            ? configured.trim()
            : "/api/payments/alipay/notify";
    return trimSlash(base) + path;
  }

  public String resolveWechatNotifyUrl() {
    Map<String, String> cfg = resolveWechatSecrets();
    String configured = cfg.getOrDefault("notifyUrl", "");
    if (StringUtils.hasText(configured) && configured.startsWith("http")) {
      return configured.trim();
    }
    String base = properties.getPayment().getPublicBaseUrl();
    if (!StringUtils.hasText(base)) {
      return configured;
    }
    String path =
        StringUtils.hasText(configured) && configured.startsWith("/")
            ? configured.trim()
            : "/api/payments/wechat/notify";
    return trimSlash(base) + path;
  }

  private static String trimSlash(String base) {
    String b = base.trim();
    while (b.endsWith("/")) {
      b = b.substring(0, b.length() - 1);
    }
    return b;
  }

  /** 供后续真实渠道接入：解密后的微信配置（含密钥） */
  public Map<String, String> resolveWechatSecrets() {
    Map<String, Object> raw = readMap(KEY_PAYMENT_WECHAT);
    Map<String, String> out = new HashMap<>();
    for (String k : List.of("mchId", "appId", "serialNo", "notifyUrl")) {
      out.put(k, str(raw, k, ""));
    }
    out.put("sandbox", String.valueOf(bool(raw, "sandbox", true)));
    for (String k : WECHAT_SECRET_FIELDS) {
      String v = str(raw, k, "");
      out.put(k, cipher.decrypt(v));
    }
    return out;
  }

  public Map<String, String> resolveAlipaySecrets() {
    Map<String, Object> raw = readMap(KEY_PAYMENT_ALIPAY);
    Map<String, String> out = new HashMap<>();
    for (String k : List.of("appId", "signType", "gateway", "notifyUrl")) {
      out.put(k, str(raw, k, ""));
    }
    out.put("sandbox", String.valueOf(bool(raw, "sandbox", true)));
    for (String k : ALIPAY_SECRET_FIELDS) {
      String v = str(raw, k, "");
      out.put(k, cipher.decrypt(v));
    }
    return out;
  }

  private OpsPaymentSettingsResponse toPaymentResponse() {
    Map<String, Object> runtime = readMap(KEY_PAYMENT_RUNTIME);
    Map<String, Object> wechat = readMap(KEY_PAYMENT_WECHAT);
    Map<String, Object> alipay = readMap(KEY_PAYMENT_ALIPAY);
    LocalDateTime latest = latestUpdated(KEY_PAYMENT_RUNTIME, KEY_PAYMENT_WECHAT, KEY_PAYMENT_ALIPAY);
    String notifyWechat;
    String notifyAlipay;
    try {
      notifyWechat = resolveWechatNotifyUrl();
      if (!StringUtils.hasText(notifyWechat)) {
        notifyWechat = "/api/payments/wechat/notify";
      }
    } catch (Exception e) {
      notifyWechat = "/api/payments/wechat/notify";
    }
    try {
      notifyAlipay = resolveAlipayNotifyUrl();
    } catch (BizException e) {
      notifyAlipay = "/api/payments/alipay/notify（请配置 PAYMENT_PUBLIC_BASE_URL）";
    }
    return OpsPaymentSettingsResponse.builder()
        .mockEnabled(isPaymentMockEnabled())
        .wechatEnabled(bool(runtime, "wechatEnabled", true))
        .alipayEnabled(bool(runtime, "alipayEnabled", true))
        .wechat(
            OpsPaymentSettingsResponse.Wechat.builder()
                .mchId(str(wechat, "mchId", ""))
                .appId(str(wechat, "appId", ""))
                .serialNo(str(wechat, "serialNo", ""))
                .notifyUrl(notifyWechat)
                .sandbox(bool(wechat, "sandbox", true))
                .apiV3Key(maskSecret(str(wechat, "apiV3Key", "")))
                .privateKey(maskSecret(str(wechat, "privateKey", "")))
                .platformCert(maskSecret(str(wechat, "platformCert", "")))
                .build())
        .alipay(
            OpsPaymentSettingsResponse.Alipay.builder()
                .appId(str(alipay, "appId", ""))
                .signType(str(alipay, "signType", "RSA2"))
                .gateway(str(alipay, "gateway", ""))
                .notifyUrl(notifyAlipay)
                .sandbox(bool(alipay, "sandbox", true))
                .privateKey(maskSecret(str(alipay, "privateKey", "")))
                .alipayPublicKey(maskSecret(str(alipay, "alipayPublicKey", "")))
                .build())
        .updatedAt(latest == null ? null : DateTimes.format(latest))
        .build();
  }

  private OpsPaymentSettingsResponse.SecretField maskSecret(String stored) {
    String plain = cipher.isEncrypted(stored) ? cipher.decrypt(stored) : stored;
    boolean configured = StringUtils.hasText(plain);
    String masked = configured ? "********" : "";
    if (configured && plain.length() >= 4 && !plain.contains("\n") && plain.length() <= 64) {
      masked = "****" + plain.substring(plain.length() - 4);
    }
    return OpsPaymentSettingsResponse.SecretField.builder()
        .configured(configured)
        .masked(masked)
        .build();
  }

  private void putSecret(
      Map<String, Object> map, String field, String incoming, List<String> changed, String label) {
    if (!StringUtils.hasText(incoming)) {
      return;
    }
    map.put(field, cipher.encrypt(incoming.trim()));
    changed.add(label);
  }

  /** 回调 URL 仅接受 http(s) 绝对地址；相对路径由 PAYMENT_PUBLIC_BASE_URL 拼装，不入库脏数据。 */
  private void putAbsoluteUrl(
      Map<String, Object> map, String field, String incoming, List<String> changed, String label) {
    if (!StringUtils.hasText(incoming)) {
      return;
    }
    String v = incoming.trim();
    if (!v.startsWith("http://") && !v.startsWith("https://")) {
      return;
    }
    putPlain(map, field, v, changed, label);
  }

  private void putPlain(
      Map<String, Object> map, String field, String incoming, List<String> changed, String label) {
    if (incoming == null) {
      return;
    }
    String next = incoming.trim();
    Object prev = map.get(field);
    if (prev == null || !next.equals(String.valueOf(prev))) {
      map.put(field, next);
      changed.add(label);
    } else {
      map.put(field, next);
    }
  }

  private void putIfPresent(
      Map<String, Object> map, String field, Object value, List<String> changed) {
    putIfPresent(map, field, value, changed, field);
  }

  private void putIfPresent(
      Map<String, Object> map, String field, Object value, List<String> changed, String label) {
    if (value == null) {
      return;
    }
    Object prev = map.get(field);
    if (prev == null || !value.equals(prev)) {
      changed.add(label);
    }
    map.put(field, value);
  }

  private void upsert(String key, Map<String, Object> value, Long adminId) {
    String json;
    try {
      json = objectMapper.writeValueAsString(value);
    } catch (Exception e) {
      throw new BizException(500, "配置序列化失败");
    }
    PlatformSetting row = find(key);
    LocalDateTime now = LocalDateTime.now();
    if (row == null) {
      row = new PlatformSetting();
      row.setSettingKey(key);
      row.setSettingValue(json);
      row.setUpdatedBy(adminId);
      row.setCreatedAt(now);
      row.setUpdatedAt(now);
      platformSettingMapper.insert(row);
    } else {
      row.setSettingValue(json);
      row.setUpdatedBy(adminId);
      row.setUpdatedAt(now);
      platformSettingMapper.updateById(row);
    }
  }

  private PlatformSetting find(String key) {
    return platformSettingMapper.selectOne(
        new LambdaQueryWrapper<PlatformSetting>().eq(PlatformSetting::getSettingKey, key).last("LIMIT 1"));
  }

  private Map<String, Object> readMap(String key) {
    PlatformSetting row = find(key);
    if (row == null || !StringUtils.hasText(row.getSettingValue())) {
      return new LinkedHashMap<>();
    }
    try {
      return objectMapper.readValue(
          row.getSettingValue(), new TypeReference<LinkedHashMap<String, Object>>() {});
    } catch (Exception e) {
      return new LinkedHashMap<>();
    }
  }

  private LocalDateTime latestUpdated(String... keys) {
    LocalDateTime latest = null;
    for (String key : keys) {
      PlatformSetting row = find(key);
      if (row != null && row.getUpdatedAt() != null) {
        if (latest == null || row.getUpdatedAt().isAfter(latest)) {
          latest = row.getUpdatedAt();
        }
      }
    }
    return latest;
  }

  private boolean isProdLike() {
    String p = activeProfile == null ? "" : activeProfile.toLowerCase();
    return p.contains("prod") || p.contains("pre") || p.contains("staging");
  }

  private static String str(Map<String, Object> map, String key, String def) {
    Object v = map.get(key);
    if (v == null) {
      return def;
    }
    String s = String.valueOf(v);
    return s.isBlank() ? def : s;
  }

  private static boolean bool(Map<String, Object> map, String key, boolean def) {
    Object v = map.get(key);
    if (v == null) {
      return def;
    }
    if (v instanceof Boolean b) {
      return b;
    }
    return Boolean.parseBoolean(String.valueOf(v));
  }

  private static int intVal(Map<String, Object> map, String key, int def) {
    Object v = map.get(key);
    if (v == null) {
      return def;
    }
    if (v instanceof Number n) {
      return n.intValue();
    }
    try {
      return Integer.parseInt(String.valueOf(v));
    } catch (Exception e) {
      return def;
    }
  }

  private void writeAdminLog(
      UserAccount admin,
      String action,
      String targetType,
      Long targetId,
      String summary,
      Map<String, ?> detail,
      String ip,
      String ua) {
    OperationLog log = new OperationLog();
    log.setAdminUserId(admin.getId());
    log.setOperatorUserId(admin.getId());
    log.setLogCategory("admin");
    log.setAction(action);
    log.setTargetType(targetType);
    log.setTargetId(targetId);
    log.setChangeSummary(summary);
    if (detail != null) {
      try {
        log.setChangeDetail(objectMapper.writeValueAsString(detail));
      } catch (Exception e) {
        log.setChangeDetail(null);
      }
    }
    log.setIpAddress(StringUtils.hasText(ip) ? ip : "0.0.0.0");
    log.setUserAgent(ua);
    log.setCreatedAt(LocalDateTime.now());
    operationLogMapper.insert(log);
  }
}
