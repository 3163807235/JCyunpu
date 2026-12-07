import request from '@/utils/http'
import { isGenealogyMockEnabled } from '@/mock/auth'
import { mockGetPublicGenealogy, mockListPublicGenealogies } from '@/mock/explore'

/** 寻根 · 公开族谱分页检索 · OpenAPI §9.1 */
export function fetchPublicGenealogies(params: Api.Explore.SearchParams) {
  if (isGenealogyMockEnabled()) return mockListPublicGenealogies(params)
  const query: Record<string, string | number> = {
    current: params.current || 1,
    size: params.size || 12
  }
  const keyword = params.keyword?.trim()
  const surname = params.surname?.trim()
  if (keyword) query.keyword = keyword
  if (surname) query.surname = surname
  return request.get<Api.Common.PaginatedResponse<Api.Explore.Card>>({
    url: '/api/public/genealogies',
    params: query,
    showErrorMessage: false
  })
}

/** 寻根 · 公开族谱只读详情 */
export function fetchPublicGenealogyDetail(id: number) {
  if (isGenealogyMockEnabled()) return mockGetPublicGenealogy(id)
  return request.get<Api.Explore.Detail>({
    url: `/api/public/genealogies/${id}`,
    showErrorMessage: false
  })
}

/** 公开套餐价目 · 运营商品配置映射官网（无需登录） */
export function fetchPublicPlans() {
  return request.get<Api.Subscription.PlanOption[]>({
    url: '/api/public/plans',
    showErrorMessage: false
  })
}
