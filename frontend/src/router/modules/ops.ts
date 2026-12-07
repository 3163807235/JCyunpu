import { AppRouteRecord } from '@/types/router'

const OPS_ROLES = ['R_SUPER', 'R_ADMIN', 'R_CS', 'R_CS_AFTERSALE']

/**
 * 运营后台（产品文档 §2 后台最小集 · 模块 N）
 * 角色见 v3.1.11 平台运营角色专题；菜单另用 meta.permissions 细控
 */
export const opsRoutes: AppRouteRecord = {
  path: '/ops',
  name: 'Ops',
  component: '/index/index',
  redirect: '/ops/dashboard',
  meta: {
    title: 'menus.ops.title',
    icon: 'ri:shield-star-line',
    roles: OPS_ROLES
  },
  children: [
    {
      path: 'dashboard',
      name: 'OpsDashboard',
      component: '/ops/dashboard',
      meta: {
        title: 'menus.ops.dashboard',
        icon: 'ri:dashboard-2-line',
        keepAlive: false,
        roles: OPS_ROLES,
        permissions: ['ops:dashboard:view']
      }
    },
    {
      path: 'users',
      name: 'OpsUsers',
      component: '/ops/users',
      meta: {
        title: 'menus.ops.users',
        icon: 'ri:user-settings-line',
        keepAlive: false,
        roles: OPS_ROLES,
        permissions: ['ops:users:view']
      }
    },
    {
      path: 'orders',
      name: 'OpsOrders',
      component: '/ops/orders',
      meta: {
        title: 'menus.ops.orders',
        icon: 'ri:bill-line',
        keepAlive: false,
        roles: OPS_ROLES,
        permissions: ['ops:orders:view']
      }
    },
    {
      path: 'catalog',
      name: 'OpsCatalog',
      component: '/ops/catalog',
      meta: {
        title: 'menus.ops.catalog',
        icon: 'ri:price-tag-3-line',
        keepAlive: false,
        roles: OPS_ROLES,
        permissions: ['ops:catalog:view']
      }
    },
    {
      path: 'admins',
      name: 'OpsAdmins',
      component: '/ops/admins',
      meta: {
        title: 'menus.ops.admins',
        icon: 'ri:admin-line',
        keepAlive: false,
        roles: OPS_ROLES,
        permissions: ['ops:admins:view']
      }
    },
    {
      path: 'roles',
      name: 'OpsRoles',
      component: '/ops/roles',
      meta: {
        title: 'menus.ops.roles',
        icon: 'ri:shield-user-line',
        keepAlive: false,
        roles: OPS_ROLES,
        permissions: ['ops:roles:view']
      }
    },
    {
      path: 'audit',
      name: 'OpsAudit',
      component: '/ops/audit',
      meta: {
        title: 'menus.ops.audit',
        icon: 'ri:file-list-3-line',
        keepAlive: false,
        roles: OPS_ROLES,
        permissions: ['ops:audit:view']
      }
    },
    {
      path: 'settings',
      name: 'OpsSettings',
      component: '/ops/settings',
      meta: {
        title: 'menus.ops.settings',
        icon: 'ri:settings-3-line',
        keepAlive: false,
        roles: OPS_ROLES,
        permissions: ['ops:settings:view']
      }
    }
  ]
}
