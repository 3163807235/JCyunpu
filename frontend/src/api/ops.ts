import request from '@/utils/http'

/** 运营后台 DTO · OpenAPI §13；与后端 Ops*Response 对齐 */
export type OpsAccountStatus = 'normal' | 'frozen'
export type OpsUserAlert = 'expireSoon' | 'quotaExhausted' | ''

export interface OpsUserItem {
  id: number
  nickName: string
  phone: string
  email?: string
  avatarUrl?: string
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

export interface OpsOrderItem {
  id: number
  orderNo: string
  productType: string
  productName: string
  amount: number
  paymentMethod?: string
  paymentStatus: Api.Subscription.PaymentStatus
  paidAt?: string
  createdAt: string
  refundReason?: string
  refundedAt?: string
  adminRemark?: string
  grantedQuota?: Record<string, number>
  userNick?: string
  userPhone?: string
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
  alert?: OpsUserAlert
}) {
  return request.get<Api.Common.PaginatedResponse<OpsUserItem>>({
    url: '/api/ops/users',
    params
  })
}

export function fetchOpsUserDetail(id: number) {
  return request.get<OpsUserItem>({ url: `/api/ops/users/${id}` })
}

export function fetchOpsUpdateUserRemark(id: number, remark: string) {
  return request.put<OpsUserItem>({
    url: `/api/ops/users/${id}/remark`,
    data: { remark }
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

export function fetchOpsOrderList(params?: {
  current?: number
  size?: number
  paymentStatus?: Api.Subscription.PaymentStatus | ''
  keyword?: string
}) {
  return request.get<Api.Common.PaginatedResponse<OpsOrderItem>>({
    url: '/api/ops/orders',
    params
  })
}

export function fetchOpsUpdateOrderRemark(id: number, remark: string) {
  return request.put<OpsOrderItem>({
    url: `/api/ops/orders/${id}/remark`,
    data: { remark }
  })
}

export function fetchOpsRefundOrder(id: number, reason: string) {
  return request.post<OpsOrderItem>({
    url: `/api/ops/orders/${id}/refund`,
    data: { reason }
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

/** 平台参数配置 · 产品 §2.3 Tab5 / v3.1.10 */
export interface OpsSettings {
  platformName: string
  registerEnabled: boolean
  trialPersonQuota: number
  defaultStorageMb: number
  updatedAt?: string
}

export interface OpsSecretField {
  configured: boolean
  masked: string
}

export interface OpsPaymentSettings {
  mockEnabled: boolean
  wechatEnabled: boolean
  alipayEnabled: boolean
  wechat: {
    mchId: string
    appId: string
    serialNo: string
    notifyUrl: string
    sandbox: boolean
    apiV3Key: OpsSecretField
    privateKey: OpsSecretField
    platformCert: OpsSecretField
  }
  alipay: {
    appId: string
    signType: string
    gateway: string
    notifyUrl: string
    sandbox: boolean
    privateKey: OpsSecretField
    alipayPublicKey: OpsSecretField
  }
  updatedAt?: string
}

export function fetchOpsSettings() {
  return request.get<OpsSettings>({ url: '/api/ops/settings' })
}

export function fetchOpsUpdateSettings(data: Partial<OpsSettings>) {
  return request.put<OpsSettings>({ url: '/api/ops/settings', data })
}

export function fetchOpsPaymentSettings() {
  return request.get<OpsPaymentSettings>({ url: '/api/ops/settings/payment' })
}

export function fetchOpsUpdatePaymentSettings(data: Record<string, unknown>) {
  return request.put<OpsPaymentSettings>({ url: '/api/ops/settings/payment', data })
}

/** 商品配置 / 调价 · 产品 §2.3 页面 04 Tab1 */
export interface OpsCatalogPlan {
  planType: string
  name: string
  price: number
  enabled: boolean
  durationDays: number
  personQuota: number
  storageQuotaMb: number
  maxCollaborators: number
  maxContinuationCount: number
  maxGenealogyCount: number
  allowPdfExport: boolean
  allowBatchExport: boolean
  ocrMonthly: number
  features?: string[]
}

export interface OpsCatalogPack {
  id: string
  productType: string
  name: string
  amount: number
  enabled: boolean
  personAdd: number
  storageAddMb: number
}

export interface OpsCatalog {
  plans: OpsCatalogPlan[]
  packs: OpsCatalogPack[]
  updatedAt?: string
}

export function fetchOpsCatalog() {
  return request.get<OpsCatalog>({ url: '/api/ops/catalog' })
}

export function fetchOpsUpdateCatalog(data: {
  plans?: Partial<OpsCatalogPlan>[]
  packs?: Partial<OpsCatalogPack>[]
}) {
  return request.put<OpsCatalog>({ url: '/api/ops/catalog', data })
}

/** 平台运营角色 / 管理员 · v3.1.11 */
export interface OpsRoleItem {
  roleCode: string
  name: string
  description?: string
  permissions: string[]
  builtin: boolean
  editable: boolean
}

export interface OpsAdminItem {
  id: number
  nickName: string
  phone: string
  roles: string[]
  status: number
  lastLoginAt?: string
  createdAt?: string
}

export function fetchOpsRoles() {
  return request.get<OpsRoleItem[]>({ url: '/api/ops/roles' })
}

export function fetchOpsUpdateRolePermissions(roleCode: string, permissions: string[]) {
  return request.put<OpsRoleItem>({
    url: `/api/ops/roles/${roleCode}/permissions`,
    data: { permissions }
  })
}

export function fetchOpsAdmins() {
  return request.get<OpsAdminItem[]>({ url: '/api/ops/admins' })
}

export function fetchOpsGrantAdmin(phone: string, roles: string[]) {
  return request.post<OpsAdminItem>({ url: '/api/ops/admins', data: { phone, roles } })
}

export function fetchOpsUpdateAdmin(
  id: number,
  data: { roles?: string[]; status?: number }
) {
  return request.put<OpsAdminItem>({ url: `/api/ops/admins/${id}`, data })
}

export function fetchOpsRevokeAdmin(id: number) {
  return request.post<void>({ url: `/api/ops/admins/${id}/revoke` })
}
