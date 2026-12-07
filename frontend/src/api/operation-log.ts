import request from '@/utils/http'
import { isMockEnabled } from '@/mock/auth'
import {
  mockGetOperationLog,
  mockListOperationLogOperators,
  mockListOperationLogs
} from '@/mock/operation-log'

/** 族谱操作日志 · OpenAPI §12 / 产品 §1.7.17、前台页面 12 */

export function fetchOperationLogList(params: Api.OperationLog.ListParams) {
  if (isMockEnabled()) {
    return mockListOperationLogs(params)
  }
  const { genealogyId, current, size, logCategory, operatorUserId, startDate, endDate, keyword } =
    params
  return request.get<Api.Common.PaginatedResponse<Api.OperationLog.Item>>({
    url: `/api/genealogy/${genealogyId}/operation-logs`,
    params: {
      current,
      size,
      ...(logCategory ? { logCategory } : {}),
      ...(operatorUserId ? { operatorUserId } : {}),
      ...(startDate ? { startDate } : {}),
      ...(endDate ? { endDate } : {}),
      ...(keyword ? { keyword } : {})
    }
  })
}

export function fetchOperationLogOperators(genealogyId: number) {
  if (isMockEnabled()) {
    return mockListOperationLogOperators(genealogyId)
  }
  return request.get<Api.OperationLog.OperatorOption[]>({
    url: `/api/genealogy/${genealogyId}/operation-logs/operators`
  })
}

export function fetchOperationLogDetail(genealogyId: number, id: number) {
  if (isMockEnabled()) {
    return mockGetOperationLog(genealogyId, id)
  }
  return request.get<Api.OperationLog.Item>({
    url: `/api/genealogy/${genealogyId}/operation-logs/${id}`
  })
}
