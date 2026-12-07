package com.jcyunpu.platform.rbac;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** 平台运营权限码 · 对齐《平台运营角色与权限设计说明》§3 */
public final class OpsPermissions {

  private OpsPermissions() {}

  public static final String DASHBOARD_VIEW = "ops:dashboard:view";
  public static final String USERS_VIEW = "ops:users:view";
  public static final String USERS_REMARK = "ops:users:remark";
  public static final String USERS_FREEZE = "ops:users:freeze";
  public static final String USERS_EXPORT = "ops:users:export";
  public static final String ORDERS_VIEW = "ops:orders:view";
  public static final String ORDERS_REMARK = "ops:orders:remark";
  public static final String ORDERS_REFUND = "ops:orders:refund";
  public static final String CATALOG_VIEW = "ops:catalog:view";
  public static final String CATALOG_EDIT = "ops:catalog:edit";
  public static final String AUDIT_VIEW = "ops:audit:view";
  public static final String SETTINGS_VIEW = "ops:settings:view";
  public static final String SETTINGS_EDIT = "ops:settings:edit";
  public static final String SETTINGS_PAYMENT = "ops:settings:payment";
  public static final String ADMINS_VIEW = "ops:admins:view";
  public static final String ADMINS_EDIT = "ops:admins:edit";
  public static final String ROLES_VIEW = "ops:roles:view";
  public static final String ROLES_EDIT = "ops:roles:edit";
  public static final String TICKETS_VIEW = "ops:tickets:view";
  public static final String TICKETS_HANDLE = "ops:tickets:handle";

  public static final List<String> ALL =
      List.of(
          DASHBOARD_VIEW,
          USERS_VIEW,
          USERS_REMARK,
          USERS_FREEZE,
          USERS_EXPORT,
          ORDERS_VIEW,
          ORDERS_REMARK,
          ORDERS_REFUND,
          CATALOG_VIEW,
          CATALOG_EDIT,
          AUDIT_VIEW,
          SETTINGS_VIEW,
          SETTINGS_EDIT,
          SETTINGS_PAYMENT,
          ADMINS_VIEW,
          ADMINS_EDIT,
          ROLES_VIEW,
          ROLES_EDIT,
          TICKETS_VIEW,
          TICKETS_HANDLE);

  public static final Set<String> OPS_ROLE_CODES =
      Set.of("R_SUPER", "R_ADMIN", "R_CS", "R_CS_AFTERSALE");

  public static boolean isOpsRole(String code) {
    return code != null && OPS_ROLE_CODES.contains(code.trim().toUpperCase());
  }

  public static Set<String> knownPermissionSet() {
    return new LinkedHashSet<>(ALL);
  }
}
