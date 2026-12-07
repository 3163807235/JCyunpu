import { useUserStore } from '@/store/modules/user'

/** 是否拥有运营权限码（登录 info.permissions / buttons） */
export function hasOpsPermission(code: string | string[]) {
  const userStore = useUserStore()
  const perms = userStore.info?.permissions || userStore.info?.buttons || []
  const need = Array.isArray(code) ? code : [code]
  return need.some((c) => perms.includes(c))
}

/** 权限码中文名 · 对齐平台运营角色专题 §3 */
export const OPS_PERMISSION_LABELS: Record<string, string> = {
  'ops:dashboard:view': '工作台 · 查看',
  'ops:users:view': '用户账号 · 查看',
  'ops:users:remark': '用户账号 · 备注',
  'ops:users:freeze': '用户账号 · 冻结/解冻',
  'ops:users:export': '用户账号 · 导出',
  'ops:orders:view': '订单列表 · 查看',
  'ops:orders:remark': '订单列表 · 备注',
  'ops:orders:refund': '订单列表 · 售后退款',
  'ops:catalog:view': '商品配置 · 查看',
  'ops:catalog:edit': '商品配置 · 调价/上下架',
  'ops:audit:view': '审计日志 · 查看',
  'ops:settings:view': '参数配置 · 查看',
  'ops:settings:edit': '参数配置 · 保存基础参数',
  'ops:settings:payment': '参数配置 · 支付商户',
  'ops:admins:view': '管理员 · 查看',
  'ops:admins:edit': '管理员 · 授予/编辑',
  'ops:roles:view': '角色权限 · 查看',
  'ops:roles:edit': '角色权限 · 配置',
  'ops:tickets:view': '工单客服 · 查看（预留）',
  'ops:tickets:handle': '工单客服 · 处理（预留）'
}

export const OPS_PERMISSION_GROUPS: { title: string; codes: string[] }[] = [
  {
    title: '工作台',
    codes: ['ops:dashboard:view']
  },
  {
    title: '用户账号',
    codes: ['ops:users:view', 'ops:users:remark', 'ops:users:freeze', 'ops:users:export']
  },
  {
    title: '订单列表',
    codes: ['ops:orders:view', 'ops:orders:remark', 'ops:orders:refund']
  },
  {
    title: '商品配置',
    codes: ['ops:catalog:view', 'ops:catalog:edit']
  },
  {
    title: '审计与参数',
    codes: [
      'ops:audit:view',
      'ops:settings:view',
      'ops:settings:edit',
      'ops:settings:payment'
    ]
  },
  {
    title: '管理员与角色',
    codes: ['ops:admins:view', 'ops:admins:edit', 'ops:roles:view', 'ops:roles:edit']
  },
  {
    title: '工单客服（预留）',
    codes: ['ops:tickets:view', 'ops:tickets:handle']
  }
]

export function opsPermissionLabel(code: string) {
  return OPS_PERMISSION_LABELS[code] || code
}
