package com.jcyunpu.platform.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jcyunpu.common.exception.BizException;
import com.jcyunpu.platform.entity.PlatformRole;
import com.jcyunpu.platform.mapper.PlatformRoleMapper;
import com.jcyunpu.platform.rbac.OpsPermissions;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Slf4j
@Service
@RequiredArgsConstructor
public class PlatformRoleService {

  private final PlatformRoleMapper platformRoleMapper;
  private final ObjectMapper objectMapper;
  private final AtomicReference<List<PlatformRole>> cache = new AtomicReference<>();

  public void invalidateCache() {
    cache.set(null);
  }

  public List<PlatformRole> listRoles() {
    List<PlatformRole> cached = cache.get();
    if (cached != null) {
      return cached;
    }
    try {
      List<PlatformRole> rows =
          platformRoleMapper.selectList(
              new LambdaQueryWrapper<PlatformRole>().orderByAsc(PlatformRole::getId));
      cache.set(rows);
      return rows;
    } catch (Exception e) {
      log.error("[platform_role] list failed", e);
      String msg = e.getMessage() == null ? "" : e.getMessage();
      if (msg.contains("platform_role") || msg.contains("doesn't exist") || msg.contains("不存在")) {
        throw new BizException(
            50010, "缺少 platform_role 表或未执行 Flyway V14，请在云库执行迁移后再打开角色权限");
      }
      throw new BizException(50011, "加载平台角色失败：" + e.getClass().getSimpleName());
    }
  }

  public PlatformRole findByCode(String code) {
    if (!StringUtils.hasText(code)) {
      return null;
    }
    String c = code.trim().toUpperCase(Locale.ROOT);
    return listRoles().stream()
        .filter(r -> c.equalsIgnoreCase(r.getRoleCode()))
        .findFirst()
        .orElse(null);
  }

  public List<String> parseRoleCodes(String rolesCsv) {
    if (!StringUtils.hasText(rolesCsv)) {
      return List.of();
    }
    return Arrays.stream(rolesCsv.split(","))
        .map(String::trim)
        .filter(StringUtils::hasText)
        .map(s -> s.toUpperCase(Locale.ROOT))
        .distinct()
        .toList();
  }

  public boolean hasAnyOpsRole(String rolesCsv) {
    return parseRoleCodes(rolesCsv).stream().anyMatch(OpsPermissions::isOpsRole);
  }

  public Set<String> resolvePermissions(String rolesCsv) {
    Set<String> out = new LinkedHashSet<>();
    for (String code : parseRoleCodes(rolesCsv)) {
      if (!OpsPermissions.isOpsRole(code)) {
        continue;
      }
      if ("R_SUPER".equals(code)) {
        out.addAll(OpsPermissions.ALL);
        continue;
      }
      PlatformRole role = findByCode(code);
      if (role == null || role.getStatus() == null || role.getStatus() != 1) {
        continue;
      }
      out.addAll(readPermissions(role.getPermissions()));
    }
    return out;
  }

  public boolean hasPermission(String rolesCsv, String permission) {
    if (!StringUtils.hasText(permission)) {
      return false;
    }
    return resolvePermissions(rolesCsv).contains(permission);
  }

  public List<String> readPermissions(String json) {
    if (!StringUtils.hasText(json)) {
      return List.of();
    }
    try {
      List<String> list = objectMapper.readValue(json, new TypeReference<List<String>>() {});
      return list == null ? List.of() : list;
    } catch (Exception e) {
      return List.of();
    }
  }

  public String writePermissions(List<String> permissions) {
    Set<String> known = OpsPermissions.knownPermissionSet();
    List<String> cleaned =
        (permissions == null ? List.<String>of() : permissions)
            .stream().filter(known::contains).distinct().collect(Collectors.toCollection(ArrayList::new));
    try {
      return objectMapper.writeValueAsString(cleaned);
    } catch (Exception e) {
      throw new IllegalStateException("权限序列化失败", e);
    }
  }
}
