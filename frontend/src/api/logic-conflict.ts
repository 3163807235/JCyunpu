import request from '@/utils/http'
import { isWorkflowMockEnabled } from '@/mock/auth'
import {
  mockListLogicConflicts,
  mockUpdateLogicConflictStatus
} from '@/mock/logic-conflict'

/** 逻辑冲突检测 · 产品 §1.4 / OpenAPI §6 */

export function fetchLogicConflicts(genealogyId: number) {
  if (isWorkflowMockEnabled()) return mockListLogicConflicts(genealogyId)
  return request.get<Api.Review.LogicConflictList>({
    url: `/api/genealogy/${genealogyId}/logic-conflicts`
  })
}

export function fetchUpdateLogicConflictStatus(
  genealogyId: number,
  conflictKey: string,
  status: Api.Review.LogicConflictStatus
) {
  if (isWorkflowMockEnabled()) {
    return mockUpdateLogicConflictStatus(genealogyId, conflictKey, status)
  }
  return request.patch<Api.Review.LogicConflictItem>({
    url: `/api/genealogy/${genealogyId}/logic-conflicts/${encodeURIComponent(conflictKey)}`,
    data: { status }
  })
}
