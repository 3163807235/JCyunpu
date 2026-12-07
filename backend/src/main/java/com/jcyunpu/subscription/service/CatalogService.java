package com.jcyunpu.subscription.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jcyunpu.audit.entity.OperationLog;
import com.jcyunpu.audit.mapper.OperationLogMapper;
import com.jcyunpu.common.exception.BizException;
import com.jcyunpu.common.util.DateTimes;
import com.jcyunpu.ops.dto.OpsCatalogPackItem;
import com.jcyunpu.ops.dto.OpsCatalogPlanItem;
import com.jcyunpu.ops.dto.OpsCatalogResponse;
import com.jcyunpu.ops.dto.UpdateOpsCatalogRequest;
import com.jcyunpu.ops.support.AdminGuard;
import com.jcyunpu.platform.rbac.OpsPermissions;
import com.jcyunpu.platform.entity.PlatformSetting;
import com.jcyunpu.platform.mapper.PlatformSettingMapper;
import com.jcyunpu.subscription.catalog.PlanCatalog;
import com.jcyunpu.subscription.dto.ExpandPackResponse;
import com.jcyunpu.subscription.dto.PlanOptionResponse;
import com.jcyunpu.user.entity.UserAccount;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 商品目录 · 产品 §2.3 订单与财务 Tab1 商品配置；默认目录 + platform_setting 覆盖。
 */
@Service
@RequiredArgsConstructor
public class CatalogService {

  public static final String KEY_PLANS = "catalog.plans";
  public static final String KEY_PACKS = "catalog.packs";

  private final PlatformSettingMapper platformSettingMapper;
  private final ObjectMapper objectMapper;
  private final AdminGuard adminGuard;
  private final OperationLogMapper operationLogMapper;

  private final AtomicReference<Map<String, Map<String, Object>>> planOverridesCache =
      new AtomicReference<>();
  private final AtomicReference<Map<String, Map<String, Object>>> packOverridesCache =
      new AtomicReference<>();

  /** 前台 / 官网：仅上架商品 */
  public List<PlanOptionResponse> listPlansForSale() {
    return listPlans(false);
  }

  public List<ExpandPackResponse> listPacksForSale() {
    return listPacks(false);
  }

  public Optional<PlanOptionResponse> findPlan(String planType) {
    if (!StringUtils.hasText(planType)) {
      return Optional.empty();
    }
    return listPlans(true).stream()
        .filter(p -> planType.equalsIgnoreCase(p.getPlanType()))
        .findFirst();
  }

  /** 下单：仅上架套餐 */
  public Optional<PlanOptionResponse> findPlanForSale(String planType) {
    if (!StringUtils.hasText(planType)) {
      return Optional.empty();
    }
    return listPlansForSale().stream()
        .filter(p -> planType.equalsIgnoreCase(p.getPlanType()))
        .findFirst();
  }

  public Optional<ExpandPackResponse> findPack(String packId) {
    if (!StringUtils.hasText(packId)) {
      return Optional.empty();
    }
    return listPacks(true).stream().filter(p -> packId.equals(p.getId())).findFirst();
  }

  public Optional<ExpandPackResponse> findPackForSale(String packId) {
    if (!StringUtils.hasText(packId)) {
      return Optional.empty();
    }
    return listPacksForSale().stream().filter(p -> packId.equals(p.getId())).findFirst();
  }

  public OpsCatalogResponse getOpsCatalog() {
    adminGuard.requirePermission(OpsPermissions.CATALOG_VIEW);
    List<OpsCatalogPlanItem> plans = new ArrayList<>();
    for (PlanOptionResponse base : PlanCatalog.PLANS) {
      PlanOptionResponse merged = mergePlan(base, planOverrides().get(base.getPlanType()));
      boolean enabled = isEnabled(planOverrides().get(base.getPlanType()), true);
      plans.add(toOpsPlan(merged, enabled));
    }
    List<OpsCatalogPackItem> packs = new ArrayList<>();
    for (ExpandPackResponse base : PlanCatalog.EXPAND_PACKS) {
      ExpandPackResponse merged = mergePack(base, packOverrides().get(base.getId()));
      boolean enabled = isEnabled(packOverrides().get(base.getId()), true);
      packs.add(toOpsPack(merged, enabled));
    }
    LocalDateTime latest = latestUpdated(KEY_PLANS, KEY_PACKS);
    return OpsCatalogResponse.builder()
        .plans(plans)
        .packs(packs)
        .updatedAt(latest == null ? null : DateTimes.format(latest))
        .build();
  }

  @Transactional
  public OpsCatalogResponse updateOpsCatalog(UpdateOpsCatalogRequest req, String ip, String ua) {
    UserAccount admin = adminGuard.requirePermission(OpsPermissions.CATALOG_EDIT);
    List<String> changed = new ArrayList<>();

    if (req.getPlans() != null) {
      Map<String, Map<String, Object>> next = new LinkedHashMap<>(planOverrides());
      for (UpdateOpsCatalogRequest.PlanPatch patch : req.getPlans()) {
        if (!StringUtils.hasText(patch.getPlanType())) {
          continue;
        }
        String key = patch.getPlanType().toLowerCase(Locale.ROOT);
        boolean known =
            PlanCatalog.PLANS.stream().anyMatch(p -> key.equalsIgnoreCase(p.getPlanType()));
        if (!known) {
          throw new BizException(22020, "未知套餐类型：" + patch.getPlanType());
        }
        if ("trial".equals(key) && patch.getPrice() != null && patch.getPrice() != 0) {
          throw new BizException(22021, "试用套餐价格固定为 0");
        }
        Map<String, Object> row = new LinkedHashMap<>(next.getOrDefault(key, Map.of()));
        applyPlanPatch(row, patch, changed, key);
        next.put(key, row);
      }
      upsert(KEY_PLANS, next, admin.getId());
      planOverridesCache.set(null);
    }

    if (req.getPacks() != null) {
      Map<String, Map<String, Object>> next = new LinkedHashMap<>(packOverrides());
      for (UpdateOpsCatalogRequest.PackPatch patch : req.getPacks()) {
        if (!StringUtils.hasText(patch.getId())) {
          continue;
        }
        String key = patch.getId();
        boolean known = PlanCatalog.EXPAND_PACKS.stream().anyMatch(p -> key.equals(p.getId()));
        if (!known) {
          throw new BizException(22022, "未知扩容包：" + patch.getId());
        }
        Map<String, Object> row = new LinkedHashMap<>(next.getOrDefault(key, Map.of()));
        applyPackPatch(row, patch, changed, key);
        next.put(key, row);
      }
      upsert(KEY_PACKS, next, admin.getId());
      packOverridesCache.set(null);
    }

    if (!changed.isEmpty()) {
      // change_summary 仅 VARCHAR(512)；明细放 change_detail，避免 Data truncation 整单回滚
      String summary =
          "更新商品配置（" + changed.size() + " 项）";
      writeAdminLog(
          admin,
          "catalog.update",
          "platform_setting",
          null,
          summary,
          Map.of("fields", changed),
          ip,
          ua);
    }
    return getOpsCatalog();
  }

  private List<PlanOptionResponse> listPlans(boolean includeDisabled) {
    List<PlanOptionResponse> out = new ArrayList<>();
    Map<String, Map<String, Object>> overrides = planOverrides();
    for (PlanOptionResponse base : PlanCatalog.PLANS) {
      Map<String, Object> ov = overrides.get(base.getPlanType());
      if (!includeDisabled && !isEnabled(ov, true)) {
        continue;
      }
      out.add(mergePlan(base, ov));
    }
    return out;
  }

  private List<ExpandPackResponse> listPacks(boolean includeDisabled) {
    List<ExpandPackResponse> out = new ArrayList<>();
    Map<String, Map<String, Object>> overrides = packOverrides();
    for (ExpandPackResponse base : PlanCatalog.EXPAND_PACKS) {
      Map<String, Object> ov = overrides.get(base.getId());
      if (!includeDisabled && !isEnabled(ov, true)) {
        continue;
      }
      out.add(mergePack(base, ov));
    }
    return out;
  }

  private PlanOptionResponse mergePlan(PlanOptionResponse base, Map<String, Object> ov) {
    if (ov == null || ov.isEmpty()) {
      return base;
    }
    return PlanOptionResponse.builder()
        .planType(base.getPlanType())
        .name(str(ov, "name", base.getName()))
        .price(intVal(ov, "price", base.getPrice()))
        .durationDays(intVal(ov, "durationDays", base.getDurationDays()))
        .personQuota(intVal(ov, "personQuota", base.getPersonQuota()))
        .storageQuotaMb(intVal(ov, "storageQuotaMb", base.getStorageQuotaMb()))
        .maxCollaborators(intVal(ov, "maxCollaborators", base.getMaxCollaborators()))
        .maxContinuationCount(intVal(ov, "maxContinuationCount", base.getMaxContinuationCount()))
        .maxGenealogyCount(intVal(ov, "maxGenealogyCount", base.getMaxGenealogyCount()))
        .allowPdfExport(bool(ov, "allowPdfExport", Boolean.TRUE.equals(base.getAllowPdfExport())))
        .allowBatchExport(bool(ov, "allowBatchExport", Boolean.TRUE.equals(base.getAllowBatchExport())))
        .ocrMonthly(intVal(ov, "ocrMonthly", base.getOcrMonthly()))
        .features(base.getFeatures())
        .build();
  }

  private ExpandPackResponse mergePack(ExpandPackResponse base, Map<String, Object> ov) {
    if (ov == null || ov.isEmpty()) {
      return base;
    }
    return ExpandPackResponse.builder()
        .id(base.getId())
        .productType(base.getProductType())
        .name(str(ov, "name", base.getName()))
        .amount(intVal(ov, "amount", base.getAmount()))
        .personAdd(intVal(ov, "personAdd", base.getPersonAdd()))
        .storageAddMb(intVal(ov, "storageAddMb", base.getStorageAddMb()))
        .build();
  }

  private void applyPlanPatch(
      Map<String, Object> row,
      UpdateOpsCatalogRequest.PlanPatch patch,
      List<String> changed,
      String key) {
    put(row, "name", patch.getName(), changed, "plan." + key + ".name");
    put(row, "price", patch.getPrice(), changed, "plan." + key + ".price");
    put(row, "enabled", patch.getEnabled(), changed, "plan." + key + ".enabled");
    put(row, "durationDays", patch.getDurationDays(), changed, "plan." + key + ".durationDays");
    put(row, "personQuota", patch.getPersonQuota(), changed, "plan." + key + ".personQuota");
    put(row, "storageQuotaMb", patch.getStorageQuotaMb(), changed, "plan." + key + ".storageQuotaMb");
    put(
        row,
        "maxCollaborators",
        patch.getMaxCollaborators(),
        changed,
        "plan." + key + ".maxCollaborators");
    put(
        row,
        "maxContinuationCount",
        patch.getMaxContinuationCount(),
        changed,
        "plan." + key + ".maxContinuationCount");
    put(
        row,
        "maxGenealogyCount",
        patch.getMaxGenealogyCount(),
        changed,
        "plan." + key + ".maxGenealogyCount");
    put(row, "allowPdfExport", patch.getAllowPdfExport(), changed, "plan." + key + ".allowPdfExport");
    put(
        row,
        "allowBatchExport",
        patch.getAllowBatchExport(),
        changed,
        "plan." + key + ".allowBatchExport");
    put(row, "ocrMonthly", patch.getOcrMonthly(), changed, "plan." + key + ".ocrMonthly");
  }

  private void applyPackPatch(
      Map<String, Object> row,
      UpdateOpsCatalogRequest.PackPatch patch,
      List<String> changed,
      String key) {
    put(row, "name", patch.getName(), changed, "pack." + key + ".name");
    put(row, "amount", patch.getAmount(), changed, "pack." + key + ".amount");
    put(row, "enabled", patch.getEnabled(), changed, "pack." + key + ".enabled");
    put(row, "personAdd", patch.getPersonAdd(), changed, "pack." + key + ".personAdd");
    put(row, "storageAddMb", patch.getStorageAddMb(), changed, "pack." + key + ".storageAddMb");
  }

  private void put(
      Map<String, Object> row, String field, Object value, List<String> changed, String label) {
    if (value == null) {
      return;
    }
    Object prev = row.get(field);
    if (prev == null || !value.equals(prev)) {
      changed.add(label);
    }
    row.put(field, value);
  }

  private OpsCatalogPlanItem toOpsPlan(PlanOptionResponse p, boolean enabled) {
    return OpsCatalogPlanItem.builder()
        .planType(p.getPlanType())
        .name(p.getName())
        .price(p.getPrice())
        .enabled(enabled)
        .durationDays(p.getDurationDays())
        .personQuota(p.getPersonQuota())
        .storageQuotaMb(p.getStorageQuotaMb())
        .maxCollaborators(p.getMaxCollaborators())
        .maxContinuationCount(p.getMaxContinuationCount())
        .maxGenealogyCount(p.getMaxGenealogyCount())
        .allowPdfExport(p.getAllowPdfExport())
        .allowBatchExport(p.getAllowBatchExport())
        .ocrMonthly(p.getOcrMonthly())
        .features(p.getFeatures())
        .build();
  }

  private OpsCatalogPackItem toOpsPack(ExpandPackResponse p, boolean enabled) {
    return OpsCatalogPackItem.builder()
        .id(p.getId())
        .productType(p.getProductType())
        .name(p.getName())
        .amount(p.getAmount())
        .enabled(enabled)
        .personAdd(p.getPersonAdd())
        .storageAddMb(p.getStorageAddMb())
        .build();
  }

  private Map<String, Map<String, Object>> planOverrides() {
    Map<String, Map<String, Object>> cached = planOverridesCache.get();
    if (cached != null) {
      return cached;
    }
    Map<String, Map<String, Object>> loaded = readNestedMap(KEY_PLANS);
    planOverridesCache.set(loaded);
    return loaded;
  }

  private Map<String, Map<String, Object>> packOverrides() {
    Map<String, Map<String, Object>> cached = packOverridesCache.get();
    if (cached != null) {
      return cached;
    }
    Map<String, Map<String, Object>> loaded = readNestedMap(KEY_PACKS);
    packOverridesCache.set(loaded);
    return loaded;
  }

  private Map<String, Map<String, Object>> readNestedMap(String key) {
    PlatformSetting row = find(key);
    if (row == null || !StringUtils.hasText(row.getSettingValue())) {
      return new LinkedHashMap<>();
    }
    try {
      Map<String, Object> raw =
          objectMapper.readValue(
              row.getSettingValue(), new TypeReference<LinkedHashMap<String, Object>>() {});
      Map<String, Map<String, Object>> out = new LinkedHashMap<>();
      for (Map.Entry<String, Object> e : raw.entrySet()) {
        if (e.getValue() instanceof Map<?, ?> m) {
          Map<String, Object> inner = new LinkedHashMap<>();
          for (Map.Entry<?, ?> ie : m.entrySet()) {
            inner.put(String.valueOf(ie.getKey()), ie.getValue());
          }
          out.put(e.getKey(), inner);
        }
      }
      return out;
    } catch (Exception ex) {
      return new LinkedHashMap<>();
    }
  }

  private void upsert(String key, Map<String, Map<String, Object>> value, Long adminId) {
    String json;
    try {
      json = objectMapper.writeValueAsString(value);
    } catch (Exception e) {
      throw new BizException(500, "商品配置序列化失败");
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
        new LambdaQueryWrapper<PlatformSetting>()
            .eq(PlatformSetting::getSettingKey, key)
            .last("LIMIT 1"));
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

  private static boolean isEnabled(Map<String, Object> ov, boolean def) {
    if (ov == null || !ov.containsKey("enabled")) {
      return def;
    }
    return bool(ov, "enabled", def);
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

  private static int intVal(Map<String, Object> map, String key, Integer def) {
    Object v = map.get(key);
    if (v == null) {
      return def == null ? 0 : def;
    }
    if (v instanceof Number n) {
      return n.intValue();
    }
    try {
      return Integer.parseInt(String.valueOf(v));
    } catch (Exception e) {
      return def == null ? 0 : def;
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
    log.setChangeSummary(truncate(summary, 500));
    if (detail != null) {
      try {
        log.setChangeDetail(objectMapper.writeValueAsString(detail));
      } catch (Exception e) {
        log.setChangeDetail(null);
      }
    }
    log.setIpAddress(StringUtils.hasText(ip) ? ip : "0.0.0.0");
    log.setUserAgent(truncate(ua, 250));
    log.setCreatedAt(LocalDateTime.now());
    operationLogMapper.insert(log);
  }

  private static String truncate(String s, int max) {
    if (s == null) {
      return null;
    }
    return s.length() <= max ? s : s.substring(0, max);
  }
}
