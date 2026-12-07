package com.jcyunpu.ops.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jcyunpu.audit.entity.OperationLog;
import com.jcyunpu.audit.mapper.OperationLogMapper;
import com.jcyunpu.common.exception.BizException;
import com.jcyunpu.common.util.DateTimes;
import com.jcyunpu.ops.dto.GrantOpsAdminRequest;
import com.jcyunpu.ops.dto.OpsAdminItemResponse;
import com.jcyunpu.ops.dto.OpsRoleItemResponse;
import com.jcyunpu.ops.dto.UpdateOpsAdminRequest;
import com.jcyunpu.ops.dto.UpdateOpsRolePermissionsRequest;
import com.jcyunpu.ops.support.AdminGuard;
import com.jcyunpu.platform.entity.PlatformRole;
import com.jcyunpu.platform.mapper.PlatformRoleMapper;
import com.jcyunpu.platform.rbac.OpsPermissions;
import com.jcyunpu.platform.service.PlatformRoleService;
import com.jcyunpu.user.entity.UserAccount;
import com.jcyunpu.user.mapper.UserAccountMapper;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/** 平台运营角色 / 管理员 · v3.1.11 */
@Service
@RequiredArgsConstructor
public class OpsRbacService {

  private final AdminGuard adminGuard;
  private final PlatformRoleService platformRoleService;
  private final PlatformRoleMapper platformRoleMapper;
  private final UserAccountMapper userAccountMapper;
  private final OperationLogMapper operationLogMapper;
  private final ObjectMapper objectMapper;

  public List<OpsRoleItemResponse> listRoles() {
    adminGuard.requirePermission(OpsPermissions.ROLES_VIEW);
    List<OpsRoleItemResponse> out = new ArrayList<>();
    for (PlatformRole role : platformRoleService.listRoles()) {
      boolean superRole = "R_SUPER".equalsIgnoreCase(role.getRoleCode());
      out.add(
          OpsRoleItemResponse.builder()
              .roleCode(role.getRoleCode())
              .name(role.getName())
              .description(role.getDescription())
              .permissions(
                  superRole
                      ? OpsPermissions.ALL
                      : platformRoleService.readPermissions(role.getPermissions()))
              .builtin(role.getBuiltin() != null && role.getBuiltin() == 1)
              .editable(!superRole)
              .build());
    }
    return out;
  }

  @Transactional
  public OpsRoleItemResponse updateRolePermissions(
      String roleCode, UpdateOpsRolePermissionsRequest req, String ip, String ua) {
    UserAccount admin = adminGuard.requirePermission(OpsPermissions.ROLES_EDIT);
    if (!StringUtils.hasText(roleCode)) {
      throw new BizException(400, "角色码不能为空");
    }
    if ("R_SUPER".equalsIgnoreCase(roleCode)) {
      throw new BizException(40302, "超级管理员权限不可修改");
    }
    PlatformRole role = platformRoleService.findByCode(roleCode);
    if (role == null) {
      throw new BizException(404, "角色不存在");
    }
    List<String> before = platformRoleService.readPermissions(role.getPermissions());
    String json = platformRoleService.writePermissions(req.getPermissions());
    role.setPermissions(json);
    role.setUpdatedAt(LocalDateTime.now());
    platformRoleMapper.updateById(role);
    platformRoleService.invalidateCache();
    writeAdminLog(
        admin,
        "roles.update",
        "platform_role",
        role.getId(),
        "更新角色权限：" + role.getRoleCode(),
        Map.of("before", before, "after", platformRoleService.readPermissions(json)),
        ip,
        ua);
    return listRoles().stream()
        .filter(r -> roleCode.equalsIgnoreCase(r.getRoleCode()))
        .findFirst()
        .orElseThrow();
  }

  public List<OpsAdminItemResponse> listAdmins() {
    adminGuard.requirePermission(OpsPermissions.ADMINS_VIEW);
    List<UserAccount> all =
        userAccountMapper.selectList(
            new LambdaQueryWrapper<UserAccount>().orderByDesc(UserAccount::getUpdatedAt));
    List<OpsAdminItemResponse> out = new ArrayList<>();
    for (UserAccount u : all) {
      if (!platformRoleService.hasAnyOpsRole(u.getRoles())) {
        continue;
      }
      out.add(toAdminItem(u));
    }
    return out;
  }

  @Transactional
  public OpsAdminItemResponse grantAdmin(GrantOpsAdminRequest req, String ip, String ua) {
    UserAccount operator = adminGuard.requirePermission(OpsPermissions.ADMINS_EDIT);
    UserAccount user =
        userAccountMapper.selectOne(
            new LambdaQueryWrapper<UserAccount>()
                .eq(UserAccount::getPhone, req.getPhone().trim())
                .last("LIMIT 1"));
    if (user == null) {
      throw new BizException(20014, "用户不存在，请先注册");
    }
    Set<String> opsRoles = normalizeOpsRoles(req.getRoles());
    if (opsRoles.isEmpty()) {
      throw new BizException(400, "请至少选择一个运营角色");
    }
    String next = mergeRoles(user.getRoles(), opsRoles, true);
    assertNotRemovingLastSuper(user.getId(), user.getRoles(), next);
    user.setRoles(next);
    user.setUpdatedAt(LocalDateTime.now());
    userAccountMapper.updateById(user);
    writeAdminLog(
        operator,
        "admins.grant",
        "user",
        user.getId(),
        "授予运营角色：" + maskPhone(user.getPhone()),
        Map.of("roles", platformRoleService.parseRoleCodes(next)),
        ip,
        ua);
    return toAdminItem(user);
  }

  @Transactional
  public OpsAdminItemResponse updateAdmin(Long id, UpdateOpsAdminRequest req, String ip, String ua) {
    UserAccount operator = adminGuard.requirePermission(OpsPermissions.ADMINS_EDIT);
    UserAccount user = userAccountMapper.selectById(id);
    if (user == null) {
      throw new BizException(20014, "用户不存在");
    }
    String before = user.getRoles();
    if (req.getRoles() != null) {
      Set<String> opsRoles = normalizeOpsRoles(req.getRoles());
      String next = mergeRoles(user.getRoles(), opsRoles, false);
      assertNotRemovingLastSuper(user.getId(), before, next);
      user.setRoles(next);
    }
    if (req.getStatus() != null) {
      if (req.getStatus() != 1 && req.getStatus() != 2) {
        throw new BizException(400, "状态无效");
      }
      if (req.getStatus() == 2 && AdminGuard.hasSuperRole(user.getRoles())) {
        long supers = countActiveSupers();
        if (supers <= 1) {
          throw new BizException(40303, "不能禁用最后一个超级管理员");
        }
      }
      user.setStatus(req.getStatus());
    }
    user.setUpdatedAt(LocalDateTime.now());
    userAccountMapper.updateById(user);
    writeAdminLog(
        operator,
        "admins.update",
        "user",
        user.getId(),
        "更新运营账号：" + maskPhone(user.getPhone()),
        Map.of(
            "beforeRoles", platformRoleService.parseRoleCodes(before),
            "afterRoles", platformRoleService.parseRoleCodes(user.getRoles()),
            "status", user.getStatus()),
        ip,
        ua);
    return toAdminItem(user);
  }

  @Transactional
  public void revokeAdmin(Long id, String ip, String ua) {
    UserAccount operator = adminGuard.requirePermission(OpsPermissions.ADMINS_EDIT);
    UserAccount user = userAccountMapper.selectById(id);
    if (user == null) {
      throw new BizException(20014, "用户不存在");
    }
    String next = stripOpsRoles(user.getRoles());
    assertNotRemovingLastSuper(user.getId(), user.getRoles(), next);
    user.setRoles(next);
    user.setUpdatedAt(LocalDateTime.now());
    userAccountMapper.updateById(user);
    writeAdminLog(
        operator,
        "admins.revoke",
        "user",
        user.getId(),
        "收回运营角色：" + maskPhone(user.getPhone()),
        Map.of("roles", platformRoleService.parseRoleCodes(next)),
        ip,
        ua);
  }

  private OpsAdminItemResponse toAdminItem(UserAccount u) {
    List<String> roles =
        platformRoleService.parseRoleCodes(u.getRoles()).stream()
            .filter(OpsPermissions::isOpsRole)
            .toList();
    return OpsAdminItemResponse.builder()
        .id(u.getId())
        .nickName(u.getNickname())
        .phone(maskPhone(u.getPhone()))
        .roles(roles)
        .status(u.getStatus())
        .lastLoginAt(DateTimes.format(u.getLastLoginAt()))
        .createdAt(DateTimes.format(u.getCreatedAt()))
        .build();
  }

  private Set<String> normalizeOpsRoles(List<String> roles) {
    Set<String> out = new LinkedHashSet<>();
    for (String r : roles) {
      if (!StringUtils.hasText(r)) {
        continue;
      }
      String code = r.trim().toUpperCase(Locale.ROOT);
      if (!OpsPermissions.isOpsRole(code)) {
        throw new BizException(400, "非法运营角色：" + r);
      }
      if (platformRoleService.findByCode(code) == null) {
        throw new BizException(400, "角色未配置：" + code);
      }
      out.add(code);
    }
    return out;
  }

  /** keepNonOps=true：保留原 R_USER 等；false：用 opsRoles 替换全部运营角色，保留非运营 */
  private String mergeRoles(String current, Set<String> opsRoles, boolean union) {
    LinkedHashSet<String> next = new LinkedHashSet<>();
    next.add("R_USER");
    for (String c : platformRoleService.parseRoleCodes(current)) {
      if (!OpsPermissions.isOpsRole(c) && !"R_USER".equals(c)) {
        next.add(c);
      }
      if (union && OpsPermissions.isOpsRole(c)) {
        next.add(c);
      }
    }
    next.addAll(opsRoles);
    return String.join(",", next);
  }

  private String stripOpsRoles(String current) {
    return platformRoleService.parseRoleCodes(current).stream()
        .filter(c -> !OpsPermissions.isOpsRole(c))
        .collect(Collectors.collectingAndThen(Collectors.toCollection(LinkedHashSet::new), s -> {
          s.add("R_USER");
          return String.join(",", s);
        }));
  }

  private void assertNotRemovingLastSuper(Long userId, String before, String after) {
    boolean had = AdminGuard.hasSuperRole(before);
    boolean has = AdminGuard.hasSuperRole(after);
    if (had && !has && countActiveSupersExcluding(userId) == 0) {
      throw new BizException(40303, "不能移除最后一个超级管理员");
    }
  }

  private long countActiveSupers() {
    return countActiveSupersExcluding(null);
  }

  private long countActiveSupersExcluding(Long excludeUserId) {
    List<UserAccount> all = userAccountMapper.selectList(null);
    long n = 0;
    for (UserAccount u : all) {
      if (excludeUserId != null && excludeUserId.equals(u.getId())) {
        continue;
      }
      if (u.getStatus() != null && u.getStatus() != 1) {
        continue;
      }
      if (AdminGuard.hasSuperRole(u.getRoles())) {
        n++;
      }
    }
    return n;
  }

  private static String maskPhone(String phone) {
    if (!StringUtils.hasText(phone) || phone.length() < 7) {
      return phone;
    }
    return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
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
    String s = summary == null ? "" : summary;
    log.setChangeSummary(s.length() > 500 ? s.substring(0, 500) : s);
    if (detail != null) {
      try {
        log.setChangeDetail(objectMapper.writeValueAsString(detail));
      } catch (Exception e) {
        log.setChangeDetail(null);
      }
    }
    log.setIpAddress(StringUtils.hasText(ip) ? ip : "0.0.0.0");
    log.setUserAgent(ua == null ? null : (ua.length() > 250 ? ua.substring(0, 250) : ua));
    log.setCreatedAt(LocalDateTime.now());
    operationLogMapper.insert(log);
  }
}
