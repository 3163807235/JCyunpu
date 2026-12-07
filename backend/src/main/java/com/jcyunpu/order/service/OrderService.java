package com.jcyunpu.order.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jcyunpu.common.api.PageResult;
import com.jcyunpu.common.config.JcyunpuProperties;
import com.jcyunpu.common.context.UserContext;
import com.jcyunpu.common.exception.BizException;
import com.jcyunpu.common.util.DateTimes;
import com.jcyunpu.order.entity.Order;
import com.jcyunpu.order.mapper.OrderMapper;
import com.jcyunpu.payment.AlipayPagePayResult;
import com.jcyunpu.payment.PaymentClient;
import com.jcyunpu.platform.service.PlatformSettingService;
import com.jcyunpu.quota.entity.QuotaTransaction;
import com.jcyunpu.quota.mapper.QuotaTransactionMapper;
import com.jcyunpu.quota.service.QuotaService;
import com.jcyunpu.subscription.dto.ExpandPackResponse;
import com.jcyunpu.subscription.dto.OrderItemResponse;
import com.jcyunpu.subscription.dto.PlanOptionResponse;
import com.jcyunpu.subscription.dto.PurchaseExpandRequest;
import com.jcyunpu.subscription.dto.PurchasePlanRequest;
import com.jcyunpu.subscription.entity.Subscription;
import com.jcyunpu.subscription.mapper.SubscriptionMapper;
import com.jcyunpu.subscription.service.CatalogService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderService {

  private final OrderMapper orderMapper;
  private final SubscriptionMapper subscriptionMapper;
  private final QuotaTransactionMapper quotaTransactionMapper;
  private final QuotaService quotaService;
  private final PlatformSettingService platformSettingService;
  private final CatalogService catalogService;
  private final PaymentClient paymentClient;
  private final JcyunpuProperties properties;
  private final ObjectMapper objectMapper;

  @Transactional
  public OrderItemResponse purchasePlan(PurchasePlanRequest req) {
    Long userId = requireUserId();
    Long tenantId = requireTenantId();
    if ("trial".equalsIgnoreCase(req.getPlanType())) {
      throw new BizException(22010, "试用套餐不可购买");
    }
    PlanOptionResponse plan =
        catalogService
            .findPlanForSale(req.getPlanType())
            .orElseThrow(() -> new BizException(22011, "套餐不存在或已下架"));

    String payMethod = normalizePay(req.getPaymentMethod());
    assertChannelEnabled(payMethod);

    Subscription current = latestSubscription(tenantId);
    boolean sameActive =
        current != null
            && current.getStatus() != null
            && current.getStatus() == 1
            && (current.getExpireDate() == null || !current.getExpireDate().isBefore(LocalDateTime.now()))
            && plan.getPlanType().equalsIgnoreCase(current.getPlanType());
    String productType = sameActive ? "renewal" : "subscription";
    String productName = sameActive ? plan.getName() + "·续费" : plan.getName();

    LocalDateTime now = LocalDateTime.now();
    Order order = newOrder(tenantId, userId, productType, productName, plan.getPrice(), payMethod, now);
    Map<String, Integer> granted = new HashMap<>();
    granted.put("person", plan.getPersonQuota());
    granted.put("storageMb", plan.getStorageQuotaMb());
    order.setGrantedQuota(writeJson(granted));
    order.setSettleSnapshot(writeSettlePlan(plan, Boolean.TRUE.equals(req.getAutoRenew())));
    orderMapper.insert(order);

    if (platformSettingService.isPaymentMockEnabled()) {
      settlePlan(order, current, plan, Boolean.TRUE.equals(req.getAutoRenew()), userId, tenantId, now);
      return toResponse(orderMapper.selectById(order.getId()), null, null, true);
    }
    AlipayPagePayResult pay = beginChannelPay(order);
    return toResponse(orderMapper.selectById(order.getId()), pay.payQrUrl(), pay.payFormHtml(), false);
  }

  @Transactional
  public OrderItemResponse purchaseExpand(PurchaseExpandRequest req) {
    Long userId = requireUserId();
    Long tenantId = requireTenantId();
    ExpandPackResponse pack =
        catalogService
            .findPackForSale(req.getPackId())
            .orElseThrow(() -> new BizException(22013, "扩容包不存在或已下架"));

    String payMethod = normalizePay(req.getPaymentMethod());
    assertChannelEnabled(payMethod);

    Subscription sub = quotaService.requireActiveSubscription(tenantId);
    if ("trial".equalsIgnoreCase(sub.getPlanType())) {
      throw new BizException(22014, "试用套餐不支持购买扩容包，请先升级");
    }

    LocalDateTime now = LocalDateTime.now();
    Order order =
        newOrder(
            tenantId,
            userId,
            pack.getProductType(),
            pack.getName(),
            pack.getAmount(),
            payMethod,
            now);
    Map<String, Integer> granted = new HashMap<>();
    granted.put("person", pack.getPersonAdd() == null ? 0 : pack.getPersonAdd());
    granted.put("storageMb", pack.getStorageAddMb() == null ? 0 : pack.getStorageAddMb());
    order.setGrantedQuota(writeJson(granted));
    order.setSettleSnapshot(writeSettleExpand(pack));
    orderMapper.insert(order);

    if (platformSettingService.isPaymentMockEnabled()) {
      settleExpand(order, sub, pack, userId, now);
      return toResponse(orderMapper.selectById(order.getId()), null, null, true);
    }
    AlipayPagePayResult pay = beginChannelPay(order);
    return toResponse(orderMapper.selectById(order.getId()), pay.payQrUrl(), pay.payFormHtml(), false);
  }

  /** 支付宝异步通知：验签 + 幂等入账。返回是否应答 success。 */
  @Transactional
  public boolean handleAlipayNotify(Map<String, String> params) {
    if (params == null || params.isEmpty()) {
      return false;
    }
    if (!paymentClient.verifyAlipayNotify(params)) {
      log.warn("[ALIPAY] notify sign verify failed out_trade_no={}", params.get("out_trade_no"));
      return false;
    }
    String tradeStatus = params.get("trade_status");
    if (!"TRADE_SUCCESS".equals(tradeStatus) && !"TRADE_FINISHED".equals(tradeStatus)) {
      log.info("[ALIPAY] ignore trade_status={} order={}", tradeStatus, params.get("out_trade_no"));
      return true;
    }
    String orderNo = params.get("out_trade_no");
    String tradeNo = params.get("trade_no");
    String totalAmount = params.get("total_amount");
    if (!StringUtils.hasText(orderNo)) {
      return false;
    }
    return settlePaidByNotify(orderNo, tradeNo, totalAmount);
  }

  /**
   * 微信异步通知 · OpenAPI §10。
   *
   * <p>正式 APIv3 加密回调解密依赖微信 SDK（尚未引入）；沙箱/联调可用明文简化体：
   * {@code out_trade_no + trade_state=SUCCESS + amount.total(分)}。
   */
  @Transactional
  public boolean handleWechatNotify(String rawBody) {
    if (!StringUtils.hasText(rawBody)) {
      return false;
    }
    try {
      var root = objectMapper.readTree(rawBody);
      if (root.has("resource") && root.get("resource").has("ciphertext")) {
        log.warn(
            "[WECHAT] encrypted APIv3 notify received; decrypt SDK not wired yet. Configure sandbox plain notify for local settle.");
        return false;
      }
      String tradeState =
          textOr(root, "trade_state", textOr(root.path("resource"), "trade_state", ""));
      if (StringUtils.hasText(tradeState) && !"SUCCESS".equalsIgnoreCase(tradeState)) {
        log.info("[WECHAT] ignore trade_state={}", tradeState);
        return true;
      }
      String orderNo = textOr(root, "out_trade_no", "");
      String tradeNo = textOr(root, "transaction_id", "");
      String amountYuan = null;
      if (root.has("amount") && root.get("amount").has("total")) {
        long fen = root.get("amount").get("total").asLong(0L);
        amountYuan =
            BigDecimal.valueOf(fen).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP)
                .toPlainString();
      } else if (root.has("total_amount")) {
        amountYuan = root.get("total_amount").asText();
      }
      if (!StringUtils.hasText(orderNo)) {
        return false;
      }
      // 明文联调仅允许沙箱商户配置，避免正式环境误用
      Map<String, String> cfg = platformSettingService.resolveWechatSecrets();
      boolean sandbox = "true".equalsIgnoreCase(cfg.getOrDefault("sandbox", "true"));
      if (!sandbox && !platformSettingService.isPaymentMockEnabled()) {
        log.warn("[WECHAT] plain notify rejected outside sandbox/mock");
        return false;
      }
      return settlePaidByNotify(orderNo, tradeNo, amountYuan);
    } catch (Exception e) {
      log.error("[WECHAT] notify parse/settle error", e);
      return false;
    }
  }

  private static String textOr(com.fasterxml.jackson.databind.JsonNode n, String field, String def) {
    if (n == null || n.isMissingNode() || !n.has(field) || n.get(field).isNull()) {
      return def;
    }
    String v = n.get(field).asText();
    return v == null ? def : v;
  }

  public PageResult<OrderItemResponse> listOrders(long current, long size, Integer paymentStatus) {
    Long tenantId = requireTenantId();
    LambdaQueryWrapper<Order> q =
        new LambdaQueryWrapper<Order>()
            .eq(Order::getTenantId, tenantId)
            .orderByDesc(Order::getCreatedAt);
    if (paymentStatus != null) {
      q.eq(Order::getPaymentStatus, paymentStatus);
    }
    Page<Order> page = orderMapper.selectPage(new Page<>(current, size), q);
    return new PageResult<>(
        page.getCurrent(),
        page.getSize(),
        page.getTotal(),
        page.getRecords().stream().map(o -> toResponse(o, null, null, null)).toList());
  }

  public OrderItemResponse detail(String orderNo) {
    Long tenantId = requireTenantId();
    Order order =
        orderMapper.selectOne(
            new LambdaQueryWrapper<Order>()
                .eq(Order::getOrderNo, orderNo)
                .eq(Order::getTenantId, tenantId)
                .last("LIMIT 1"));
    if (order == null) {
      throw new BizException(22015, "订单不存在");
    }
    return toResponse(order, null, null, null);
  }

  private AlipayPagePayResult beginChannelPay(Order order) {
    String method = order.getPaymentMethod();
    if ("alipay".equals(method)) {
      String notifyUrl = platformSettingService.resolveAlipayNotifyUrl();
      String returnUrl = buildReturnUrl(order.getOrderNo());
      return paymentClient.createAlipayPagePay(
          order.getOrderNo(),
          order.getProductName(),
          order.getAmount(),
          notifyUrl,
          returnUrl);
    }
    if ("wechat".equals(method)) {
      throw new BizException(22018, "微信支付尚未接入，请选择支付宝或开启 Mock");
    }
    throw new BizException(22016, "支付方式无效");
  }

  private boolean settlePaidByNotify(String orderNo, String tradeNo, String totalAmount) {
    Order order =
        orderMapper.selectOne(
            new LambdaQueryWrapper<Order>()
                .eq(Order::getOrderNo, orderNo)
                .last("LIMIT 1 FOR UPDATE"));
    if (order == null) {
      log.warn("[PAY] notify order missing orderNo={}", orderNo);
      return false;
    }
    if (order.getPaymentStatus() != null && order.getPaymentStatus() == 1) {
      return true;
    }
    if (order.getPaymentStatus() == null || order.getPaymentStatus() != 0) {
      log.warn("[PAY] notify bad status={} orderNo={}", order.getPaymentStatus(), orderNo);
      return false;
    }
    if (order.getExpiredAt() != null && order.getExpiredAt().isBefore(LocalDateTime.now())) {
      order.setPaymentStatus(4);
      order.setUpdatedAt(LocalDateTime.now());
      orderMapper.updateById(order);
      log.warn("[PAY] notify expired orderNo={}", orderNo);
      return false;
    }
    if (StringUtils.hasText(totalAmount) && order.getAmount() != null) {
      BigDecimal notified = new BigDecimal(totalAmount).setScale(2, RoundingMode.HALF_UP);
      BigDecimal expect = order.getAmount().setScale(2, RoundingMode.HALF_UP);
      if (notified.compareTo(expect) != 0) {
        log.warn("[PAY] amount mismatch orderNo={} expect={} got={}", orderNo, expect, notified);
        return false;
      }
    }
    if (StringUtils.hasText(tradeNo)) {
      order.setChannelTradeNo(tradeNo);
    }
    applySettleSnapshot(order);
    return true;
  }

  private void applySettleSnapshot(Order order) {
    Map<String, Object> snap = readSettle(order.getSettleSnapshot());
    if (snap == null || snap.isEmpty()) {
      throw new BizException(22023, "订单缺少入账快照");
    }
    LocalDateTime now = LocalDateTime.now();
    String kind = String.valueOf(snap.getOrDefault("kind", ""));
    Long userId = order.getCreatedBy();
    Long tenantId = order.getTenantId();
    if ("plan".equals(kind)) {
      PlanOptionResponse plan = planFromSnap(snap);
      boolean autoRenew = boolSnap(snap, "autoRenew");
      Subscription current = latestSubscription(tenantId);
      settlePlan(order, current, plan, autoRenew, userId, tenantId, now);
      log.info("[PAY] plan settled orderNo={} plan={}", order.getOrderNo(), plan.getPlanType());
      return;
    }
    if ("expand".equals(kind)) {
      ExpandPackResponse pack = packFromSnap(snap);
      Subscription sub = quotaService.requireActiveSubscription(tenantId);
      settleExpand(order, sub, pack, userId, now);
      log.info("[PAY] expand settled orderNo={} pack={}", order.getOrderNo(), pack.getId());
      return;
    }
    throw new BizException(22023, "未知入账快照类型");
  }

  private void settlePlan(
      Order order,
      Subscription current,
      PlanOptionResponse plan,
      boolean autoRenew,
      Long userId,
      Long tenantId,
      LocalDateTime now) {
    order.setPaymentStatus(1);
    order.setPaidAt(now);
    order.setUpdatedAt(now);

    Subscription sub = current == null ? new Subscription() : current;
    if (current == null) {
      sub.setTenantId(tenantId);
      sub.setPersonUsed(0);
      sub.setStorageUsedMb(0);
      sub.setVersion(0L);
      sub.setCreatedAt(now);
    }
    boolean extendSame =
        current != null
            && current.getStatus() != null
            && current.getStatus() == 1
            && current.getExpireDate() != null
            && !current.getExpireDate().isBefore(now)
            && plan.getPlanType().equalsIgnoreCase(current.getPlanType());
    LocalDateTime startBase = extendSame ? current.getExpireDate() : now;
    sub.setPlanType(plan.getPlanType());
    sub.setStatus(1);
    sub.setStartDate(now);
    sub.setExpireDate(startBase.plusDays(plan.getDurationDays()));
    sub.setAutoRenew(autoRenew ? 1 : 0);
    sub.setPersonQuota(plan.getPersonQuota());
    sub.setStorageQuotaMb(plan.getStorageQuotaMb());
    sub.setMaxCollaborators(plan.getMaxCollaborators());
    sub.setMaxContinuationCount(plan.getMaxContinuationCount());
    sub.setMaxGenealogyCount(plan.getMaxGenealogyCount());
    sub.setAllowPdfExport(Boolean.TRUE.equals(plan.getAllowPdfExport()) ? 1 : 0);
    sub.setAllowBatchExport(Boolean.TRUE.equals(plan.getAllowBatchExport()) ? 1 : 0);
    sub.setOrderId(order.getId());
    sub.setUpdatedAt(now);

    if (sub.getId() == null) {
      subscriptionMapper.insert(sub);
    } else {
      if (subscriptionMapper.updateById(sub) != 1) {
        throw new BizException(22004, "订阅更新失败，请重试");
      }
    }
    order.setSubscriptionId(sub.getId());
    orderMapper.updateById(order);

    int used = quotaService.countPersonQuotaUsed(tenantId);
    int personBalance = Math.max(0, plan.getPersonQuota() - used);
    int storageUsed = sub.getStorageUsedMb() == null ? 0 : sub.getStorageUsedMb();
    int storageBalance = Math.max(0, plan.getStorageQuotaMb() - storageUsed);
    insertTx(
        tenantId,
        "person",
        "purchase",
        plan.getPersonQuota(),
        personBalance,
        userId,
        order.getId(),
        plan.getName() + "开通，额度重置为套餐上限");
    insertTx(
        tenantId,
        "storage",
        "purchase",
        plan.getStorageQuotaMb(),
        storageBalance,
        userId,
        order.getId(),
        plan.getName() + "存储额度生效");
  }

  private void settleExpand(
      Order order, Subscription sub, ExpandPackResponse pack, Long userId, LocalDateTime now) {
    order.setPaymentStatus(1);
    order.setPaidAt(now);
    order.setSubscriptionId(sub.getId());
    order.setUpdatedAt(now);
    orderMapper.updateById(order);

    int personAdd = pack.getPersonAdd() == null ? 0 : pack.getPersonAdd();
    int storageAdd = pack.getStorageAddMb() == null ? 0 : pack.getStorageAddMb();
    if (personAdd > 0) {
      sub.setPersonQuota((sub.getPersonQuota() == null ? 0 : sub.getPersonQuota()) + personAdd);
    }
    if (storageAdd > 0) {
      sub.setStorageQuotaMb(
          (sub.getStorageQuotaMb() == null ? 0 : sub.getStorageQuotaMb()) + storageAdd);
    }
    sub.setUpdatedAt(now);
    if (subscriptionMapper.updateById(sub) != 1) {
      throw new BizException(22004, "额度扩容失败，请重试");
    }

    Long tenantId = sub.getTenantId();
    if (personAdd > 0) {
      int used = quotaService.countPersonQuotaUsed(tenantId);
      int balance = Math.max(0, sub.getPersonQuota() - used);
      insertTx(tenantId, "person", "expand", personAdd, balance, userId, order.getId(), pack.getName());
    }
    if (storageAdd > 0) {
      int used = sub.getStorageUsedMb() == null ? 0 : sub.getStorageUsedMb();
      int balance = Math.max(0, sub.getStorageQuotaMb() - used);
      insertTx(
          tenantId, "storage", "expand", storageAdd, balance, userId, order.getId(), pack.getName());
    }
  }

  private Order newOrder(
      Long tenantId,
      Long userId,
      String productType,
      String productName,
      int amount,
      String paymentMethod,
      LocalDateTime now) {
    Order order = new Order();
    order.setOrderNo(nextOrderNo());
    order.setTenantId(tenantId);
    order.setProductType(productType);
    order.setProductName(productName);
    order.setAmount(BigDecimal.valueOf(amount));
    order.setOriginalAmount(BigDecimal.valueOf(amount));
    order.setDiscountAmount(BigDecimal.ZERO);
    order.setPaymentMethod(paymentMethod);
    order.setPaymentStatus(0);
    order.setCreatedBy(userId);
    order.setCreatedAt(now);
    order.setUpdatedAt(now);
    // 产品 §1.7.12：待支付 30 分钟超时
    order.setExpiredAt(now.plusMinutes(30));
    return order;
  }

  private void assertChannelEnabled(String method) {
    if ("alipay".equals(method) && !platformSettingService.isAlipayEnabled()) {
      throw new BizException(22019, "支付宝支付已关闭");
    }
    if ("wechat".equals(method) && !platformSettingService.isWechatEnabled()) {
      throw new BizException(22019, "微信支付已关闭");
    }
  }

  private String buildReturnUrl(String orderNo) {
    String base = properties.getPayment().getReturnUrl();
    if (!StringUtils.hasText(base)) {
      return "";
    }
    String sep = base.contains("?") ? "&" : "?";
    return base + sep + "orderNo=" + orderNo;
  }

  private String writeSettlePlan(PlanOptionResponse plan, boolean autoRenew) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("kind", "plan");
    m.put("planType", plan.getPlanType());
    m.put("name", plan.getName());
    m.put("autoRenew", autoRenew);
    m.put("durationDays", plan.getDurationDays());
    m.put("personQuota", plan.getPersonQuota());
    m.put("storageQuotaMb", plan.getStorageQuotaMb());
    m.put("maxCollaborators", plan.getMaxCollaborators());
    m.put("maxContinuationCount", plan.getMaxContinuationCount());
    m.put("maxGenealogyCount", plan.getMaxGenealogyCount());
    m.put("allowPdfExport", plan.getAllowPdfExport());
    m.put("allowBatchExport", plan.getAllowBatchExport());
    return writeAnyJson(m);
  }

  private String writeSettleExpand(ExpandPackResponse pack) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("kind", "expand");
    m.put("packId", pack.getId());
    m.put("name", pack.getName());
    m.put("productType", pack.getProductType());
    m.put("personAdd", pack.getPersonAdd() == null ? 0 : pack.getPersonAdd());
    m.put("storageAddMb", pack.getStorageAddMb() == null ? 0 : pack.getStorageAddMb());
    return writeAnyJson(m);
  }

  private PlanOptionResponse planFromSnap(Map<String, Object> snap) {
    return PlanOptionResponse.builder()
        .planType(strSnap(snap, "planType"))
        .name(strSnap(snap, "name"))
        .durationDays(intSnap(snap, "durationDays", 365))
        .personQuota(intSnap(snap, "personQuota", 0))
        .storageQuotaMb(intSnap(snap, "storageQuotaMb", 0))
        .maxCollaborators(intSnap(snap, "maxCollaborators", 1))
        .maxContinuationCount(intSnap(snap, "maxContinuationCount", 0))
        .maxGenealogyCount(intSnap(snap, "maxGenealogyCount", 1))
        .allowPdfExport(boolSnap(snap, "allowPdfExport"))
        .allowBatchExport(boolSnap(snap, "allowBatchExport"))
        .build();
  }

  private ExpandPackResponse packFromSnap(Map<String, Object> snap) {
    return ExpandPackResponse.builder()
        .id(strSnap(snap, "packId"))
        .name(strSnap(snap, "name"))
        .productType(strSnap(snap, "productType"))
        .personAdd(intSnap(snap, "personAdd", 0))
        .storageAddMb(intSnap(snap, "storageAddMb", 0))
        .build();
  }

  private void insertTx(
      Long tenantId,
      String quotaType,
      String changeType,
      int changeAmount,
      int balanceAfter,
      Long operatorUserId,
      Long orderId,
      String remark) {
    QuotaTransaction tx = new QuotaTransaction();
    tx.setTenantId(tenantId);
    tx.setQuotaType(quotaType);
    tx.setChangeType(changeType);
    tx.setChangeAmount(changeAmount);
    tx.setBalanceAfter(balanceAfter);
    tx.setOperatorUserId(operatorUserId);
    tx.setOrderId(orderId);
    tx.setRemark(remark);
    tx.setCreatedAt(LocalDateTime.now());
    quotaTransactionMapper.insert(tx);
  }

  private Subscription latestSubscription(Long tenantId) {
    return subscriptionMapper.selectOne(
        new LambdaQueryWrapper<Subscription>()
            .eq(Subscription::getTenantId, tenantId)
            .orderByDesc(Subscription::getExpireDate)
            .last("LIMIT 1"));
  }

  private String nextOrderNo() {
    String day = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
    long n = orderMapper.selectCount(null);
    return "GC" + day + String.format("%04d", (n % 10000) + 1);
  }

  private String normalizePay(String method) {
    if (!StringUtils.hasText(method)) {
      return "alipay";
    }
    String m = method.trim().toLowerCase(Locale.ROOT);
    if (!"wechat".equals(m) && !"alipay".equals(m)) {
      throw new BizException(22016, "支付方式无效");
    }
    return m;
  }

  private OrderItemResponse toResponse(
      Order order, String payQrUrl, String payFormHtml, Boolean mockPaid) {
    return OrderItemResponse.builder()
        .id(order.getId())
        .orderNo(order.getOrderNo())
        .productType(order.getProductType())
        .productName(order.getProductName())
        .amount(order.getAmount() == null ? 0d : order.getAmount().doubleValue())
        .paymentMethod(order.getPaymentMethod())
        .paymentStatus(order.getPaymentStatus())
        .paidAt(DateTimes.format(order.getPaidAt()))
        .createdAt(DateTimes.format(order.getCreatedAt()))
        .grantedQuota(readGranted(order.getGrantedQuota()))
        .payQrUrl(payQrUrl)
        .payFormHtml(payFormHtml)
        .mockPaid(mockPaid)
        .build();
  }

  private Map<String, Integer> readGranted(String json) {
    if (!StringUtils.hasText(json)) {
      return null;
    }
    try {
      return objectMapper.readValue(json, new TypeReference<>() {});
    } catch (Exception e) {
      return null;
    }
  }

  private Map<String, Object> readSettle(String json) {
    if (!StringUtils.hasText(json)) {
      return null;
    }
    try {
      return objectMapper.readValue(json, new TypeReference<>() {});
    } catch (Exception e) {
      return null;
    }
  }

  private String writeJson(Map<String, Integer> map) {
    return writeAnyJson(map);
  }

  private String writeAnyJson(Object map) {
    try {
      return objectMapper.writeValueAsString(map);
    } catch (Exception e) {
      return "{}";
    }
  }

  private static String strSnap(Map<String, Object> m, String k) {
    Object v = m.get(k);
    return v == null ? "" : String.valueOf(v);
  }

  private static int intSnap(Map<String, Object> m, String k, int def) {
    Object v = m.get(k);
    if (v == null) return def;
    if (v instanceof Number n) return n.intValue();
    try {
      return Integer.parseInt(String.valueOf(v));
    } catch (Exception e) {
      return def;
    }
  }

  private static boolean boolSnap(Map<String, Object> m, String k) {
    Object v = m.get(k);
    if (v instanceof Boolean b) return b;
    return "true".equalsIgnoreCase(String.valueOf(v)) || "1".equals(String.valueOf(v));
  }

  private Long requireUserId() {
    Long id = UserContext.getUserId();
    if (id == null) throw new BizException(401, "未登录");
    return id;
  }

  private Long requireTenantId() {
    Long id = UserContext.getTenantId();
    if (id == null) throw new BizException(401, "未登录");
    return id;
  }
}
