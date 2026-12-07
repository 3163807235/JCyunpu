import request from '@/utils/http'
import { EVENT_TYPE_LABELS, RULE_CATEGORY_LABELS } from '@/constants/culture'

export { RULE_CATEGORY_LABELS, EVENT_TYPE_LABELS }

/** 家规家训 / 大事记 · OpenAPI §7（真实后端） */

export function fetchFamilyRuleList(genealogyId: number) {
  return request.get<Api.FamilyRule.Item[]>({
    url: `/api/genealogy/${genealogyId}/family-rules`
  })
}

export function fetchCreateFamilyRule(
  genealogyId: number,
  params: Api.FamilyRule.FormParams,
  _userId?: number
) {
  return request.post<Api.FamilyRule.Item>({
    url: `/api/genealogy/${genealogyId}/family-rules`,
    params
  })
}

export function fetchUpdateFamilyRule(
  id: number,
  params: Partial<Api.FamilyRule.FormParams>,
  _userId?: number
) {
  return request.put<Api.FamilyRule.Item>({
    url: `/api/family-rules/${id}`,
    params
  })
}

export function fetchDeleteFamilyRule(id: number, _userId?: number) {
  return request.del<void>({
    url: `/api/family-rules/${id}`
  })
}

export function fetchReorderFamilyRules(genealogyId: number, orderedIds: number[]) {
  return request.post<Api.FamilyRule.Item[]>({
    url: `/api/genealogy/${genealogyId}/family-rules/reorder`,
    params: { orderedIds }
  })
}

export function fetchFamilyEventList(params: Api.FamilyEvent.ListParams) {
  const { genealogyId, eventType, keyword } = params
  return request.get<Api.FamilyEvent.Item[]>({
    url: `/api/genealogy/${genealogyId}/family-events`,
    params: {
      ...(eventType ? { eventType } : {}),
      ...(keyword ? { keyword } : {})
    }
  })
}

export function fetchCreateFamilyEvent(
  genealogyId: number,
  params: Api.FamilyEvent.FormParams,
  _userId?: number
) {
  return request.post<Api.FamilyEvent.Item>({
    url: `/api/genealogy/${genealogyId}/family-events`,
    params
  })
}

export function fetchUpdateFamilyEvent(
  id: number,
  params: Partial<Api.FamilyEvent.FormParams>,
  _userId?: number
) {
  return request.put<Api.FamilyEvent.Item>({
    url: `/api/family-events/${id}`,
    params
  })
}

export function fetchDeleteFamilyEvent(id: number, _userId?: number) {
  return request.del<void>({
    url: `/api/family-events/${id}`
  })
}
