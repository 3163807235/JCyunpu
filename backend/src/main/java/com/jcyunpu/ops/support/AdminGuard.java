package com.jcyunpu.ops.support;

import com.jcyunpu.common.context.UserContext;
import com.jcyunpu.common.exception.BizException;
import com.jcyunpu.platform.rbac.OpsPermissions;
import com.jcyunpu.platform.service.PlatformRoleService;
import com.jcyunpu.user.entity.UserAccount;
import com.jcyunpu.user.mapper.UserAccountMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
@RequiredArgsConstructor
public class AdminGuard {

  public static final String ROLE_ADMIN = "R_ADMIN";
  public static final String ROLE_SUPER = "R_SUPER";

  private final UserAccountMapper userAccountMapper;
  private final PlatformRoleService platformRoleService;

  /** 任一平台运营角色可进 /ops */
  public UserAccount requireAdmin() {
    UserAccount user = requireLogin();
    if (!platformRoleService.hasAnyOpsRole(user.getRoles())) {
      throw new BizException(403, "需要运营后台权限");
    }
    return user;
  }

  public UserAccount requirePermission(String permission) {
    UserAccount user = requireAdmin();
    if (!platformRoleService.hasPermission(user.getRoles(), permission)) {
      throw new BizException(403, "缺少权限：" + permission);
    }
    return user;
  }

  /** 支付商户等 · 权限码或超管角色 */
  public UserAccount requireSuperAdmin() {
    UserAccount user = requireLogin();
    if (hasSuperRole(user.getRoles())
        || platformRoleService.hasPermission(user.getRoles(), OpsPermissions.SETTINGS_PAYMENT)) {
      return user;
    }
    throw new BizException(403, "需要超级管理员权限");
  }

  private UserAccount requireLogin() {
    Long userId = UserContext.getUserId();
    if (userId == null) {
      throw new BizException(401, "未登录");
    }
    UserAccount user = userAccountMapper.selectById(userId);
    if (user == null) {
      throw new BizException(401, "未登录");
    }
    if (user.getStatus() != null && user.getStatus() != 1) {
      throw new BizException(20015, "账号已禁用");
    }
    return user;
  }

  /** @deprecated 用 {@link PlatformRoleService#hasAnyOpsRole}；保留兼容静态调用 */
  public static boolean hasAdminRole(String roles) {
    if (!StringUtils.hasText(roles)) {
      return false;
    }
    for (String r : roles.split(",")) {
      if (OpsPermissions.isOpsRole(r.trim())) {
        return true;
      }
    }
    return false;
  }

  public static boolean hasSuperRole(String roles) {
    if (!StringUtils.hasText(roles)) {
      return false;
    }
    for (String r : roles.split(",")) {
      if (ROLE_SUPER.equalsIgnoreCase(r.trim())) {
        return true;
      }
    }
    return false;
  }
}
