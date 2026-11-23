import request from '@/utils/http'

/** 运营后台 DTO · OpenAPI §13；与后端 Ops*Response 对齐 */
export type OpsAccountStatus = 'normal' | 'frozen'

export interface OpsUserItem {
  id: number
  nickName: string
  phone: string
  registeredAt: string
  planType: string
  planName: string
  expireAt?: string
  personUsed: number
  personLimit: number
  storageUsedMb: number
  storageLimitMb: number
  status: OpsAccountStatus
  freezeReason?: string
  remark?: string
}

export interface OpsAuditItem {
  id: number
  adminName: string
  action: string
  targetType: string
  targetId?: number
  summary: string
  detail?: Record<string, unknown>
  ipAddress: string
  createdAt: string
}

export interface OpsDashboardTrendPoint {
  date: string
  users: number
  genealogies: number
  orders: number
  revenue: number
}

export interface OpsDashboardRiskItem {
  level: 'warning' | 'danger' | 'info' | string
  title: string
  summary: string
  action: 'users' | 'orders' | 'audit' | string
  count: number
}

/** 与后端 OpsDashboardResponse 对齐 · 产品 §2.3 后台页面 01 */
export interface OpsDashboardStats {
  userTotal: number
  activeGenealogyUsers: number
  genealogyTotal: number
  personTotal: number
  storageUsedMb: number
  orderTodayCount: number
  orderTodayAmount: number
  orderWeekCount: number
  orderWeekAmount: number
  orderMonthCount: number
  orderMonthAmount: number
  paidUserCount: number
  projectTotal: number
  continuationCount: number
  stageCounts: Record<number, number>
  expireSoonCount: number
  quotaExhaustedCount: number
  trends: OpsDashboardTrendPoint[]
  risks: OpsDashboardRiskItem[]
}

/** 运营后台已联调真库，固定打后端（OpenAPI §13） */
export function fetchOpsDashboard() {
  return request.get<OpsDashboardStats>({ url: '/api/ops/dashboard' })
}

export function fetchOpsUserList(params: {
  current?: number
  size?: number
  keyword?: string
  status?: OpsAccountStatus | ''
  planType?: string
}) {
  return request.get<Api.Common.PaginatedResponse<OpsUserItem>>({
    url: '/api/ops/users',
    params
  })
}

export function fetchOpsFreezeUser(id: number, reason: string, _adminName?: string) {
  return request.post<OpsUserItem>({
    url: `/api/ops/users/${id}/freeze`,
    data: { reason }
  })
}

export function fetchOpsUnfreezeUser(id: number, _adminName?: string) {
  return request.post<OpsUserItem>({
    url: `/api/ops/users/${id}/unfreeze`
  })
}

export function fetchOpsOrderList(params?: Api.Subscription.OrderListParams) {
  return request.get<
    Api.Common.PaginatedResponse<
      Api.Subscription.OrderItem & { userNick?: string; userPhone?: string }
    >
  >({
    url: '/api/ops/orders',
    params
  })
}

export function fetchOpsAuditList(params: {
  current?: number
  size?: number
  keyword?: string
  action?: string
}) {
  return request.get<Api.Common.PaginatedResponse<OpsAuditItem>>({
    url: '/api/ops/audit-logs',
    params
  })
}
