import request from '@/utils/http'
import { isShareMockEnabled } from '@/mock/auth'
import {
  mockCreateShareLink,
  mockGetSharePublicView,
  mockListShareLinks,
  mockRevokeShareLink
} from '@/mock/share'

export function fetchShareLinkList(genealogyId: number) {
  if (isShareMockEnabled()) return mockListShareLinks(genealogyId)
  return request.get<Api.ShareLink.Item[]>({
    url: `/api/genealogy/${genealogyId}/share-links`
  })
}

export function fetchCreateShareLink(params: Api.ShareLink.CreateParams, userId: number) {
  if (isShareMockEnabled()) return mockCreateShareLink(params, userId)
  void userId
  return request.post<Api.ShareLink.Item>({
    url: `/api/genealogy/${params.genealogyId}/share-links`,
    data: { expireDays: params.expireDays }
  })
}

export function fetchRevokeShareLink(id: number, userId: number, genealogyId?: number) {
  if (isShareMockEnabled()) return mockRevokeShareLink(id, userId)
  if (!genealogyId) throw new Error('缺少 genealogyId')
  void userId
  return request.del<void>({
    url: `/api/genealogy/${genealogyId}/share-links/${id}`
  })
}

export function fetchSharePublicView(token: string) {
  if (isShareMockEnabled()) return mockGetSharePublicView(token)
  return request.get<Api.ShareLink.PublicView>({
    url: `/api/s/${encodeURIComponent(token)}`
  })
}
