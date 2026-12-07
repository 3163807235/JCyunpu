package com.jcyunpu.ops.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jcyunpu.attachment.entity.Attachment;
import com.jcyunpu.attachment.mapper.AttachmentMapper;
import com.jcyunpu.audit.entity.OperationLog;
import com.jcyunpu.audit.mapper.OperationLogMapper;
import com.jcyunpu.common.api.PageResult;
import com.jcyunpu.common.exception.BizException;
import com.jcyunpu.common.util.DateTimes;
import com.jcyunpu.genealogy.entity.Genealogy;
import com.jcyunpu.genealogy.mapper.GenealogyMapper;
import com.jcyunpu.ops.dto.FreezeUserRequest;
import com.jcyunpu.ops.dto.OpsAuditItemResponse;
import com.jcyunpu.ops.dto.OpsDashboardResponse;
import com.jcyunpu.ops.dto.OpsDashboardRiskItem;
import com.jcyunpu.ops.dto.OpsDashboardTrendPoint;
import com.jcyunpu.ops.dto.OpsOrderItemResponse;
import com.jcyunpu.ops.dto.OpsUserItemResponse;
import com.jcyunpu.ops.support.AdminGuard;
import com.jcyunpu.platform.rbac.OpsPermissions;
import com.jcyunpu.order.entity.Order;
import com.jcyunpu.order.mapper.OrderMapper;
import com.jcyunpu.person.entity.Person;
import com.jcyunpu.person.mapper.PersonMapper;
import com.jcyunpu.project.entity.Project;
import com.jcyunpu.project.mapper.ProjectMapper;
import com.jcyunpu.subscription.catalog.PlanCatalog;
import com.jcyunpu.subscription.dto.PlanOptionResponse;
import com.jcyunpu.subscription.entity.Subscription;
import com.jcyunpu.subscription.mapper.SubscriptionMapper;
import com.jcyunpu.tenant.entity.Tenant;
import com.jcyunpu.tenant.mapper.TenantMapper;
import com.jcyunpu.user.entity.UserAccount;
import com.jcyunpu.user.mapper.UserAccountMapper;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 运营后台 · OpenAPI §13；产品 §2.3（禁删用户，仅冻结/解冻；审计只增）
 */
@Service
@RequiredArgsConstructor
public class OpsService {

  private final AdminGuard adminGuard;
  private final UserAccountMapper userAccountMapper;
  private final TenantMapper tenantMapper;
  private final SubscriptionMapper subscriptionMapper;
  private final OrderMapper orderMapper;
  private final GenealogyMapper genealogyMapper;
  private final PersonMapper personMapper;
  private final ProjectMapper projectMapper;
  private final AttachmentMapper attachmentMapper;
  private final OperationLogMapper operationLogMapper;
  private final ObjectMapper objectMapper;

  public OpsDashboardResponse dashboard() {
    adminGuard.requirePermission(OpsPermissions.DASHBOARD_VIEW);
    LocalDateTime now = LocalDateTime.now();
    LocalDate today = now.toLocalDate();
    LocalDateTime dayStart = today.atStartOfDay();
    LocalDateTime weekStart = today.minusDays(6).atStartOfDay();
    LocalDateTime monthStart = YearMonth.from(today).atDay(1).atStartOfDay();
    LocalDateTime trendStart = today.minusDays(13).atStartOfDay();

    long userTotal = userAccountMapper.selectCount(null);
    long genealogyTotal =
        genealogyMapper.selectCount(
            new LambdaQueryWrapper<Genealogy>().ne(Genealogy::getStatus, 3));
    long personTotal =
        personMapper.selectCount(new LambdaQueryWrapper<Person>().eq(Person::getIsDeleted, 0));

    List<Attachment> atts =
        attachmentMapper.selectList(
            new LambdaQueryWrapper<Attachment>().select(Attachment::getFileSize));
    long bytes =
        atts.stream().map(Attachment::getFileSize).filter(Objects::nonNull).mapToLong(Long::longValue).sum();
    double storageMb =
        BigDecimal.valueOf(bytes)
            .divide(BigDecimal.valueOf(1024L * 1024L), 2, RoundingMode.HALF_UP)
            .doubleValue();

    List<Order> paidRecent =
        orderMapper.selectList(
            new LambdaQueryWrapper<Order>()
                .eq(Order::getPaymentStatus, 1)
                .ge(Order::getPaidAt, trendStart));
    Aggregate todayAgg = aggregateOrders(paidRecent, dayStart, null);
    Aggregate weekAgg = aggregateOrders(paidRecent, weekStart, null);
    Aggregate monthAgg = aggregateOrders(paidRecent, monthStart, null);

    long paidUserCount =
        subscriptionMapper.selectCount(
            new LambdaQueryWrapper<Subscription>()
                .eq(Subscription::getStatus, 1)
                .ne(Subscription::getPlanType, "trial"));

    Set<Long> ownerIds =
        genealogyMapper
            .selectList(
                new LambdaQueryWrapper<Genealogy>()
                    .ne(Genealogy::getStatus, 3)
                    .select(Genealogy::getOwnerUserId))
            .stream()
            .map(Genealogy::getOwnerUserId)
            .filter(Objects::nonNull)
            .collect(Collectors.toSet());

    Map<Integer, Long> stageCounts = new LinkedHashMap<>();
    for (int i = 1; i <= 5; i++) {
      stageCounts.put(i, 0L);
    }
    List<Project> projects = projectMapper.selectList(null);
    long continuationCount = 0L;
    for (Project p : projects) {
      if (p.getProjectType() != null && p.getProjectType() == 2) {
        continuationCount++;
      }
      int stage = p.getCurrentStage() == null ? 1 : p.getCurrentStage();
      if (stage < 1 || stage > 5) {
        continue;
      }
      stageCounts.merge(stage, 1L, Long::sum);
    }

    LocalDateTime soon = now.plusDays(7);
    long expireSoon =
        subscriptionMapper.selectCount(
            new LambdaQueryWrapper<Subscription>()
                .eq(Subscription::getStatus, 1)
                .ge(Subscription::getExpireDate, now)
                .le(Subscription::getExpireDate, soon));
    long exhausted =
        subscriptionMapper.selectCount(
            new LambdaQueryWrapper<Subscription>()
                .eq(Subscription::getStatus, 1)
                .apply("person_used >= person_quota"));

    List<OpsDashboardTrendPoint> trends = buildTrends(today, paidRecent);
    List<OpsDashboardRiskItem> risks = buildRisks(expireSoon, exhausted);

    return OpsDashboardResponse.builder()
        .userTotal(userTotal)
        .activeGenealogyUsers((long) ownerIds.size())
        .genealogyTotal(genealogyTotal)
        .personTotal(personTotal)
        .storageUsedMb(storageMb)
        .orderTodayCount(todayAgg.count)
        .orderTodayAmount(todayAgg.amount)
        .orderWeekCount(weekAgg.count)
        .orderWeekAmount(weekAgg.amount)
        .orderMonthCount(monthAgg.count)
        .orderMonthAmount(monthAgg.amount)
        .paidUserCount(paidUserCount)
        .projectTotal((long) projects.size())
        .continuationCount(continuationCount)
        .stageCounts(stageCounts)
        .expireSoonCount(expireSoon)
        .quotaExhaustedCount(exhausted)
        .trends(trends)
        .risks(risks)
        .build();
  }

  private record Aggregate(long count, double amount) {}

  private Aggregate aggregateOrders(
      List<Order> orders, LocalDateTime fromInclusive, LocalDateTime toExclusive) {
    long count = 0;
    BigDecimal sum = BigDecimal.ZERO;
    for (Order o : orders) {
      LocalDateTime paidAt = o.getPaidAt();
      if (paidAt == null) {
        continue;
      }
      if (fromInclusive != null && paidAt.isBefore(fromInclusive)) {
        continue;
      }
      if (toExclusive != null && !paidAt.isBefore(toExclusive)) {
        continue;
      }
      count++;
      if (o.getAmount() != null) {
        sum = sum.add(o.getAmount());
      }
    }
    return new Aggregate(count, sum.setScale(2, RoundingMode.HALF_UP).doubleValue());
  }

  private List<OpsDashboardTrendPoint> buildTrends(LocalDate today, List<Order> paidRecent) {
    DateTimeFormatter fmt = DateTimeFormatter.ISO_LOCAL_DATE;
    LocalDate from = today.minusDays(13);
    LocalDateTime fromDt = from.atStartOfDay();

    Map<LocalDate, Long> usersByDay =
        countByDay(
            userAccountMapper.selectList(
                new LambdaQueryWrapper<UserAccount>()
                    .ge(UserAccount::getCreatedAt, fromDt)
                    .select(UserAccount::getCreatedAt)),
            UserAccount::getCreatedAt);
    Map<LocalDate, Long> genealogiesByDay =
        countByDay(
            genealogyMapper.selectList(
                new LambdaQueryWrapper<Genealogy>()
                    .ge(Genealogy::getCreatedAt, fromDt)
                    .ne(Genealogy::getStatus, 3)
                    .select(Genealogy::getCreatedAt)),
            Genealogy::getCreatedAt);

    Map<LocalDate, Aggregate> ordersByDay = new HashMap<>();
    for (Order o : paidRecent) {
      if (o.getPaidAt() == null) {
        continue;
      }
      LocalDate d = o.getPaidAt().toLocalDate();
      Aggregate prev = ordersByDay.getOrDefault(d, new Aggregate(0, 0));
      double amt = o.getAmount() == null ? 0D : o.getAmount().doubleValue();
      ordersByDay.put(d, new Aggregate(prev.count + 1, prev.amount + amt));
    }

    List<OpsDashboardTrendPoint> points = new ArrayList<>(14);
    for (int i = 0; i < 14; i++) {
      LocalDate d = from.plusDays(i);
      Aggregate oa = ordersByDay.getOrDefault(d, new Aggregate(0, 0));
      points.add(
          OpsDashboardTrendPoint.builder()
              .date(d.format(fmt))
              .users(usersByDay.getOrDefault(d, 0L))
              .genealogies(genealogiesByDay.getOrDefault(d, 0L))
              .orders(oa.count)
              .revenue(
                  BigDecimal.valueOf(oa.amount).setScale(2, RoundingMode.HALF_UP).doubleValue())
              .build());
    }
    return points;
  }

  private <T> Map<LocalDate, Long> countByDay(
      List<T> rows, Function<T, LocalDateTime> timeGetter) {
    Map<LocalDate, Long> map = new HashMap<>();
    for (T row : rows) {
      LocalDateTime t = timeGetter.apply(row);
      if (t == null) {
        continue;
      }
      map.merge(t.toLocalDate(), 1L, Long::sum);
    }
    return map;
  }

  private List<OpsDashboardRiskItem> buildRisks(long expireSoon, long exhausted) {
    List<OpsDashboardRiskItem> risks = new ArrayList<>();
    if (expireSoon > 0) {
      risks.add(
          OpsDashboardRiskItem.builder()
              .level("warning")
              .title("订阅即将过期")
              .summary("7 天内到期的有效订阅，建议跟进续费")
              .action("users")
              .count(expireSoon)
              .build());
    }
    if (exhausted > 0) {
      risks.add(
          OpsDashboardRiskItem.builder()
              .level("danger")
              .title("人物额度耗尽")
              .summary("人物已用尽额度的活跃订阅租户")
              .action("users")
              .count(exhausted)
              .build());
    }

    List<OperationLog> recentAdmin =
        operationLogMapper.selectList(
            new LambdaQueryWrapper<OperationLog>()
                .eq(OperationLog::getLogCategory, "admin")
                .orderByDesc(OperationLog::getCreatedAt)
                .last("LIMIT 8"));
    Map<Long, String> nameCache = new HashMap<>();
    for (OperationLog log : recentAdmin) {
      String adminName = resolveAdminName(log.getAdminUserId(), nameCache);
      risks.add(
          OpsDashboardRiskItem.builder()
              .level("info")
              .title(adminName + " · " + (log.getAction() == null ? "操作" : log.getAction()))
              .summary(
                  StringUtils.hasText(log.getChangeSummary())
                      ? log.getChangeSummary()
                      : DateTimes.format(log.getCreatedAt()))
              .action("audit")
              .count(1L)
              .build());
    }

    if (risks.isEmpty()) {
      risks.add(
          OpsDashboardRiskItem.builder()
              .level("info")
              .title("暂无风险异动")
              .summary("平台运行平稳，可继续关注订单与用户增长")
              .action("orders")
              .count(0L)
              .build());
    }
    return risks;
  }

  private String resolveAdminName(Long adminUserId, Map<Long, String> nameCache) {
    if (adminUserId == null) {
      return "管理员";
    }
    return nameCache.computeIfAbsent(
        adminUserId,
        id -> {
          UserAccount u = userAccountMapper.selectById(id);
          if (u == null) {
            return "管理员";
          }
          return StringUtils.hasText(u.getNickname()) ? u.getNickname() : "用户" + id;
        });
  }

  public PageResult<OpsUserItemResponse> listUsers(
      long current,
      long size,
      String keyword,
      String status,
      String planType,
      String alert) {
    adminGuard.requirePermission(OpsPermissions.USERS_VIEW);
    LambdaQueryWrapper<UserAccount> q =
        new LambdaQueryWrapper<UserAccount>().orderByDesc(UserAccount::getCreatedAt);
    if (StringUtils.hasText(keyword)) {
      String kw = keyword.trim();
      q.and(
          w ->
              w.like(UserAccount::getNickname, kw)
                  .or()
                  .like(UserAccount::getPhone, kw)
                  .or()
                  .eq(UserAccount::getId, parseLongOrNeg(kw)));
    }
    if ("frozen".equalsIgnoreCase(status)) {
      q.eq(UserAccount::getStatus, 2);
    } else if ("normal".equalsIgnoreCase(status)) {
      q.eq(UserAccount::getStatus, 1);
    }
    boolean needMemoryFilter = StringUtils.hasText(planType) || StringUtils.hasText(alert);
    if (needMemoryFilter) {
      List<UserAccount> all = userAccountMapper.selectList(q);
      List<OpsUserItemResponse> filtered =
          all.stream()
              .map(this::toUserItem)
              .filter(u -> matchPlan(u, planType))
              .filter(u -> matchAlert(u, alert))
              .toList();
      long total = filtered.size();
      long from = Math.max(0, (current - 1) * size);
      List<OpsUserItemResponse> slice = filtered.stream().skip(from).limit(size).toList();
      return new PageResult<>(current, size, total, slice);
    }
    Page<UserAccount> page = userAccountMapper.selectPage(new Page<>(current, size), q);
    List<OpsUserItemResponse> records =
        page.getRecords().stream().map(this::toUserItem).toList();
    return new PageResult<>(page.getCurrent(), page.getSize(), page.getTotal(), records);
  }

  public OpsUserItemResponse getUser(Long userId) {
    adminGuard.requirePermission(OpsPermissions.USERS_VIEW);
    UserAccount user = userAccountMapper.selectById(userId);
    if (user == null) {
      throw new BizException(27002, "用户不存在");
    }
    return toUserItem(user);
  }

  @Transactional
  public OpsUserItemResponse updateUserRemark(
      Long userId, String remark, String ip, String ua) {
    UserAccount admin = adminGuard.requirePermission(OpsPermissions.USERS_REMARK);
    UserAccount user = userAccountMapper.selectById(userId);
    if (user == null) {
      throw new BizException(27002, "用户不存在");
    }
    Tenant tenant = tenantMapper.selectById(user.getTenantId());
    if (tenant == null) {
      throw new BizException(27005, "租户不存在");
    }
    String value = remark == null ? "" : remark.trim();
    tenant.setOpsRemark(StringUtils.hasText(value) ? value : null);
    tenant.setUpdatedAt(LocalDateTime.now());
    tenantMapper.updateById(tenant);
    writeAdminLog(
        admin,
        "user.remark",
        "user",
        userId,
        "更新用户「" + user.getNickname() + "」运营备注",
        Map.of("remark", value),
        ip,
        ua);
    return toUserItem(user);
  }

  @Transactional
  public OpsUserItemResponse freeze(Long userId, FreezeUserRequest req, String ip, String ua) {
    UserAccount admin = adminGuard.requirePermission(OpsPermissions.USERS_FREEZE);
    if (admin.getId().equals(userId)) {
      throw new BizException(27001, "不能冻结当前登录管理员");
    }
    UserAccount user = userAccountMapper.selectById(userId);
    if (user == null) {
      throw new BizException(27002, "用户不存在");
    }
    if (user.getStatus() != null && user.getStatus() == 2) {
      throw new BizException(27003, "用户已冻结");
    }
    String reason = req.getReason().trim();
    LocalDateTime now = LocalDateTime.now();
    user.setStatus(2);
    user.setUpdatedAt(now);
    userAccountMapper.updateById(user);

    Tenant tenant = tenantMapper.selectById(user.getTenantId());
    if (tenant != null) {
      tenant.setStatus(2);
      tenant.setFrozenReason(reason);
      tenant.setFrozenAt(now);
      tenant.setUpdatedAt(now);
      tenantMapper.updateById(tenant);
    }

    writeAdminLog(
        admin,
        "user.freeze",
        "user",
        userId,
        "冻结用户「" + user.getNickname() + "」",
        Map.of("reason", reason),
        ip,
        ua);
    return toUserItem(user);
  }

  @Transactional
  public OpsUserItemResponse unfreeze(Long userId, String ip, String ua) {
    UserAccount admin = adminGuard.requirePermission(OpsPermissions.USERS_FREEZE);
    UserAccount user = userAccountMapper.selectById(userId);
    if (user == null) {
      throw new BizException(27002, "用户不存在");
    }
    if (user.getStatus() == null || user.getStatus() != 2) {
      throw new BizException(27004, "用户未冻结");
    }
    LocalDateTime now = LocalDateTime.now();
    user.setStatus(1);
    user.setUpdatedAt(now);
    userAccountMapper.updateById(user);

    Tenant tenant = tenantMapper.selectById(user.getTenantId());
    if (tenant != null) {
      tenant.setStatus(1);
      tenant.setFrozenReason(null);
      tenant.setFrozenAt(null);
      tenant.setUpdatedAt(now);
      tenantMapper.updateById(tenant);
    }

    writeAdminLog(
        admin,
        "user.unfreeze",
        "user",
        userId,
        "解冻用户「" + user.getNickname() + "」",
        null,
        ip,
        ua);
    return toUserItem(user);
  }

  public PageResult<OpsOrderItemResponse> listOrders(
      long current, long size, Integer paymentStatus, String keyword) {
    adminGuard.requirePermission(OpsPermissions.ORDERS_VIEW);
    LambdaQueryWrapper<Order> q =
        new LambdaQueryWrapper<Order>().orderByDesc(Order::getCreatedAt);
    if (paymentStatus != null) {
      q.eq(Order::getPaymentStatus, paymentStatus);
    }
    if (StringUtils.hasText(keyword)) {
      String kw = keyword.trim();
      q.and(
          w ->
              w.like(Order::getOrderNo, kw)
                  .or()
                  .like(Order::getProductName, kw));
    }
    Page<Order> page = orderMapper.selectPage(new Page<>(current, size), q);
    List<OpsOrderItemResponse> records =
        page.getRecords().stream().map(this::toOrderItem).toList();
    // 关键词含用户昵称/手机时二次过滤（MVP 小数据）
    if (StringUtils.hasText(keyword)) {
      String kw = keyword.trim().toLowerCase(Locale.ROOT);
      List<OpsOrderItemResponse> all =
          orderMapper.selectList(q).stream().map(this::toOrderItem).toList();
      List<OpsOrderItemResponse> filtered =
          all.stream()
              .filter(
                  o ->
                      containsIgnore(o.getOrderNo(), kw)
                          || containsIgnore(o.getProductName(), kw)
                          || containsIgnore(o.getUserNick(), kw)
                          || containsIgnore(o.getUserPhone(), kw))
              .toList();
      long from = Math.max(0, (current - 1) * size);
      return new PageResult<>(
          current, size, filtered.size(), filtered.stream().skip(from).limit(size).toList());
    }
    return new PageResult<>(page.getCurrent(), page.getSize(), page.getTotal(), records);
  }

  @Transactional
  public OpsOrderItemResponse updateOrderRemark(
      Long orderId, String remark, String ip, String ua) {
    UserAccount admin = adminGuard.requirePermission(OpsPermissions.ORDERS_REMARK);
    Order order = orderMapper.selectById(orderId);
    if (order == null) {
      throw new BizException(27006, "订单不存在");
    }
    String value = remark == null ? "" : remark.trim();
    order.setAdminRemark(StringUtils.hasText(value) ? value : null);
    order.setAdminUserId(admin.getId());
    order.setUpdatedAt(LocalDateTime.now());
    orderMapper.updateById(order);
    writeAdminLog(
        admin,
        "order.remark",
        "order",
        orderId,
        "更新订单「" + order.getOrderNo() + "」备注",
        Map.of("remark", value),
        ip,
        ua);
    return toOrderItem(order);
  }

  /**
   * 售后退款：仅标记订单退款并写审计。额度回滚需人工核对（MVP 不自动冲正）。
   */
  @Transactional
  public OpsOrderItemResponse refundOrder(Long orderId, String reason, String ip, String ua) {
    UserAccount admin = adminGuard.requirePermission(OpsPermissions.ORDERS_REFUND);
    Order order = orderMapper.selectById(orderId);
    if (order == null) {
      throw new BizException(27006, "订单不存在");
    }
    if (order.getPaymentStatus() == null || order.getPaymentStatus() != 1) {
      throw new BizException(27007, "仅已支付订单可退款");
    }
    String why = reason.trim();
    LocalDateTime now = LocalDateTime.now();
    order.setPaymentStatus(3);
    order.setRefundReason(why);
    order.setRefundedAt(now);
    order.setAdminUserId(admin.getId());
    order.setUpdatedAt(now);
    orderMapper.updateById(order);
    writeAdminLog(
        admin,
        "order.refund",
        "order",
        orderId,
        "退款订单「" + order.getOrderNo() + "」",
        Map.of("reason", why, "amount", order.getAmount() == null ? 0 : order.getAmount()),
        ip,
        ua);
    return toOrderItem(order);
  }

  public PageResult<OpsAuditItemResponse> listAudits(
      long current, long size, String keyword, String action) {
    adminGuard.requirePermission(OpsPermissions.AUDIT_VIEW);
    LambdaQueryWrapper<OperationLog> q =
        new LambdaQueryWrapper<OperationLog>()
            .eq(OperationLog::getLogCategory, "admin")
            .orderByDesc(OperationLog::getCreatedAt);
    if (StringUtils.hasText(action)) {
      q.eq(OperationLog::getAction, action.trim());
    }
    if (StringUtils.hasText(keyword)) {
      String kw = keyword.trim();
      q.and(
          w ->
              w.like(OperationLog::getChangeSummary, kw)
                  .or()
                  .like(OperationLog::getAction, kw));
    }
    Page<OperationLog> page = operationLogMapper.selectPage(new Page<>(current, size), q);
    // 补管理员昵称过滤：关键词含管理员名时二次过滤
    Map<Long, String> nameCache = new HashMap<>();
    List<OpsAuditItemResponse> records =
        page.getRecords().stream().map(l -> toAuditItem(l, nameCache)).toList();
    if (StringUtils.hasText(keyword)) {
      String kw = keyword.trim().toLowerCase(Locale.ROOT);
      List<OperationLog> all = operationLogMapper.selectList(q);
      List<OpsAuditItemResponse> filtered =
          all.stream()
              .map(l -> toAuditItem(l, nameCache))
              .filter(
                  a ->
                      (a.getSummary() != null && a.getSummary().toLowerCase(Locale.ROOT).contains(kw))
                          || (a.getAdminName() != null
                              && a.getAdminName().toLowerCase(Locale.ROOT).contains(kw))
                          || (a.getAction() != null
                              && a.getAction().toLowerCase(Locale.ROOT).contains(kw)))
              .toList();
      long total = filtered.size();
      long from = Math.max(0, (current - 1) * size);
      return new PageResult<>(
          current, size, total, filtered.stream().skip(from).limit(size).toList());
    }
    return new PageResult<>(page.getCurrent(), page.getSize(), page.getTotal(), records);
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

  private OpsUserItemResponse toUserItem(UserAccount user) {
    Subscription sub =
        subscriptionMapper.selectOne(
            new LambdaQueryWrapper<Subscription>()
                .eq(Subscription::getTenantId, user.getTenantId())
                .eq(Subscription::getStatus, 1)
                .orderByDesc(Subscription::getExpireDate)
                .last("LIMIT 1"));
    if (sub == null) {
      sub =
          subscriptionMapper.selectOne(
              new LambdaQueryWrapper<Subscription>()
                  .eq(Subscription::getTenantId, user.getTenantId())
                  .orderByDesc(Subscription::getId)
                  .last("LIMIT 1"));
    }
    String planType = sub == null ? "trial" : sub.getPlanType();
    String uiPlan = toUiPlanType(planType);
    String planName =
        PlanCatalog.findPlan(planType).map(PlanOptionResponse::getName).orElse(planType);
    Tenant tenant = tenantMapper.selectById(user.getTenantId());
    boolean frozen =
        (user.getStatus() != null && user.getStatus() == 2)
            || (tenant != null && tenant.getStatus() != null && tenant.getStatus() == 2);
    return OpsUserItemResponse.builder()
        .id(user.getId())
        .nickName(user.getNickname())
        .phone(user.getPhone())
        .email(user.getEmail())
        .avatarUrl(user.getAvatarUrl())
        .registeredAt(DateTimes.format(user.getCreatedAt()))
        .planType(uiPlan)
        .planName(planName)
        .expireAt(sub == null ? null : DateTimes.format(sub.getExpireDate()))
        .personUsed(sub == null || sub.getPersonUsed() == null ? 0 : sub.getPersonUsed())
        .personLimit(sub == null || sub.getPersonQuota() == null ? 0 : sub.getPersonQuota())
        .storageUsedMb(sub == null || sub.getStorageUsedMb() == null ? 0 : sub.getStorageUsedMb())
        .storageLimitMb(
            sub == null || sub.getStorageQuotaMb() == null ? 0 : sub.getStorageQuotaMb())
        .status(frozen ? "frozen" : "normal")
        .freezeReason(tenant == null ? null : tenant.getFrozenReason())
        .remark(tenant == null ? null : tenant.getOpsRemark())
        .build();
  }

  private OpsOrderItemResponse toOrderItem(Order order) {
    String nick = null;
    String phone = null;
    if (order.getCreatedBy() != null) {
      UserAccount u = userAccountMapper.selectById(order.getCreatedBy());
      if (u != null) {
        nick = u.getNickname();
        phone = u.getPhone();
      }
    }
    Map<String, Integer> granted = null;
    if (StringUtils.hasText(order.getGrantedQuota())) {
      try {
        granted = objectMapper.readValue(order.getGrantedQuota(), new TypeReference<>() {});
      } catch (Exception ignored) {
        // ignore
      }
    }
    return OpsOrderItemResponse.builder()
        .id(order.getId())
        .orderNo(order.getOrderNo())
        .productType(order.getProductType())
        .productName(order.getProductName())
        .amount(order.getAmount() == null ? 0d : order.getAmount().doubleValue())
        .paymentMethod(order.getPaymentMethod())
        .paymentStatus(order.getPaymentStatus())
        .paidAt(DateTimes.format(order.getPaidAt()))
        .createdAt(DateTimes.format(order.getCreatedAt()))
        .refundReason(order.getRefundReason())
        .refundedAt(DateTimes.format(order.getRefundedAt()))
        .adminRemark(order.getAdminRemark())
        .grantedQuota(granted)
        .userNick(nick)
        .userPhone(phone)
        .build();
  }

  private OpsAuditItemResponse toAuditItem(OperationLog log, Map<Long, String> nameCache) {
    String adminName = "管理员";
    if (log.getAdminUserId() != null) {
      adminName =
          nameCache.computeIfAbsent(
              log.getAdminUserId(),
              id -> {
                UserAccount u = userAccountMapper.selectById(id);
                if (u == null) return "管理员";
                return StringUtils.hasText(u.getNickname()) ? u.getNickname() : u.getPhone();
              });
    }
    Map<String, Object> detail = null;
    if (StringUtils.hasText(log.getChangeDetail())) {
      try {
        detail = objectMapper.readValue(log.getChangeDetail(), new TypeReference<>() {});
      } catch (Exception ignored) {
        detail = Map.of("raw", log.getChangeDetail());
      }
    }
    return OpsAuditItemResponse.builder()
        .id(log.getId())
        .adminName(adminName)
        .action(log.getAction())
        .targetType(log.getTargetType())
        .targetId(log.getTargetId())
        .summary(log.getChangeSummary())
        .detail(detail)
        .ipAddress(log.getIpAddress())
        .createdAt(DateTimes.format(log.getCreatedAt()))
        .build();
  }

  private static String toUiPlanType(String planType) {
    if ("professional".equalsIgnoreCase(planType)) {
      return "pro";
    }
    return planType == null ? "trial" : planType;
  }

  private static boolean matchPlan(OpsUserItemResponse u, String planType) {
    if (!StringUtils.hasText(planType)) {
      return true;
    }
    String want = planType.trim().toLowerCase(Locale.ROOT);
    if ("professional".equals(want)) {
      want = "pro";
    }
    return want.equalsIgnoreCase(u.getPlanType());
  }

  private boolean matchAlert(OpsUserItemResponse u, String alert) {
    if (!StringUtils.hasText(alert)) {
      return true;
    }
    String a = alert.trim().toLowerCase(Locale.ROOT);
    if ("expiresoon".equals(a) || "expire_soon".equals(a)) {
      return isExpireSoon(u);
    }
    if ("quotaexhausted".equals(a) || "quota_exhausted".equals(a)) {
      return u.getPersonLimit() > 0 && u.getPersonUsed() >= u.getPersonLimit();
    }
    return true;
  }

  private boolean isExpireSoon(OpsUserItemResponse u) {
    if (!StringUtils.hasText(u.getExpireAt()) || "frozen".equals(u.getStatus())) {
      return false;
    }
    try {
      LocalDateTime exp =
          LocalDateTime.parse(u.getExpireAt(), DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
      LocalDateTime now = LocalDateTime.now();
      return !exp.isBefore(now) && !exp.isAfter(now.plusDays(7));
    } catch (Exception e) {
      return false;
    }
  }

  private static boolean containsIgnore(String src, String kwLower) {
    return src != null && src.toLowerCase(Locale.ROOT).contains(kwLower);
  }

  private static long parseLongOrNeg(String s) {
    try {
      return Long.parseLong(s);
    } catch (Exception e) {
      return -1L;
    }
  }
}
