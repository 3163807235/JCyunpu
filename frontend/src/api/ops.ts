import request from '@/utils/http'
import { isOpsMockEnabled } from '@/mock/auth'
import {
  mockOpsAuditList,
  mockOpsDashboard,
  mockOpsFreezeUser,
  mockOpsOrderList,
  mockOpsUnfreezeUser,
  mockOpsUserList,
  type OpsAccountStatus,
  type OpsAuditItem,
  type OpsDashboardStats,
  type OpsUserItem
} from '@/mock/ops'

export type { OpsAccountStatus, OpsAuditItem, OpsDashboardStats, OpsUserItem }

export function fetchOpsDashboard() {
  if (isOpsMockEnabled()) return mockOpsDashboard()
  return request.get<OpsDashboardStats>({ url: '/api/ops/dashboard' })
}

export function fetchOpsUserList(params: {
  current?: number
  size?: number
  keyword?: string
  status?: OpsAccountStatus | ''
  planType?: string
}) {
  if (isOpsMockEnabled()) return mockOpsUserList(params)
  return request.get<Api.Common.PaginatedResponse<OpsUserItem>>({
    url: '/api/ops/users',
    params
  })
}

export function fetchOpsFreezeUser(id: number, reason: string, adminName: string) {
  if (isOpsMockEnabled()) return mockOpsFreezeUser(id, reason, adminName)
  void adminName
  return request.post<OpsUserItem>({
    url: `/api/ops/users/${id}/freeze`,
    data: { reason }
  })
}

export function fetchOpsUnfreezeUser(id: number, adminName: string) {
  if (isOpsMockEnabled()) return mockOpsUnfreezeUser(id, adminName)
  void adminName
  return request.post<OpsUserItem>({
    url: `/api/ops/users/${id}/unfreeze`
  })
}

export function fetchOpsOrderList(params?: Api.Subscription.OrderListParams) {
  if (isOpsMockEnabled()) return mockOpsOrderList(params)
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
  if (isOpsMockEnabled()) return mockOpsAuditList(params)
  return request.get<Api.Common.PaginatedResponse<OpsAuditItem>>({
    url: '/api/ops/audit-logs',
    params
  })
}
