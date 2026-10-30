import request from '@/utils/http'
import { isGenealogyMockEnabled, isWorkflowMockEnabled } from '@/mock/auth'
import {
  mockCreateGenealogy,
  mockGetGenealogy,
  mockGetProject,
  mockIsProjectInitialized,
  mockListGenealogies,
  mockPurgeGenealogy,
  mockRestoreGenealogy,
  mockSaveProject,
  mockSoftDeleteGenealogy,
  mockUpdateGenealogy,
  mockUpdateStage
} from '@/mock/genealogy'

/**
 * 族谱 API（分开关：VITE_USE_GENEALOGY_MOCK）
 * 修谱项目 / 阶段：VITE_USE_WORKFLOW_MOCK
 */

export function fetchGenealogyList(params?: Api.Genealogy.ListParams) {
  if (isGenealogyMockEnabled()) {
    return mockListGenealogies(params)
  }
  return request.get<Api.Common.PaginatedResponse<Api.Genealogy.Item>>({
    url: '/api/genealogy/list',
    params
  })
}

export function fetchGenealogyDetail(id: number) {
  if (isGenealogyMockEnabled()) {
    return mockGetGenealogy(id)
  }
  return request.get<Api.Genealogy.Item>({
    url: `/api/genealogy/${id}`
  })
}

export function fetchCreateGenealogy(params: Api.Genealogy.CreateParams) {
  if (isGenealogyMockEnabled()) {
    return mockCreateGenealogy(params)
  }
  return request.post<Api.Genealogy.Item>({
    url: '/api/genealogy',
    params
  })
}

export function fetchUpdateGenealogy(id: number, params: Api.Genealogy.UpdateParams) {
  if (isGenealogyMockEnabled()) {
    return mockUpdateGenealogy(id, params)
  }
  return request.put<Api.Genealogy.Item>({
    url: `/api/genealogy/${id}`,
    params
  })
}

export function fetchSoftDeleteGenealogy(id: number) {
  if (isGenealogyMockEnabled()) {
    return mockSoftDeleteGenealogy(id)
  }
  return request.post<void>({
    url: `/api/genealogy/${id}/trash`
  })
}

export function fetchRestoreGenealogy(id: number) {
  if (isGenealogyMockEnabled()) {
    return mockRestoreGenealogy(id)
  }
  return request.post<Api.Genealogy.Item>({
    url: `/api/genealogy/${id}/restore`
  })
}

export function fetchPurgeGenealogy(id: number, smsCode: string) {
  if (isGenealogyMockEnabled()) {
    return mockPurgeGenealogy(id, smsCode)
  }
  // 后端 P0：拥有者鉴权即可彻底删除；smsCode 留给二次确认产品增强
  return request.del<void>({
    url: `/api/genealogy/${id}`,
    params: smsCode ? { smsCode } : undefined
  })
}

export function fetchUpdateGenealogyStage(id: number, stage: Api.Genealogy.Stage) {
  if (isWorkflowMockEnabled()) {
    return mockUpdateStage(id, stage)
  }
  return request.put<Api.Genealogy.Item>({
    url: `/api/genealogy/${id}/stage`,
    params: { stage }
  })
}

export function fetchGenealogyProject(id: number) {
  if (isWorkflowMockEnabled()) {
    return mockGetProject(id)
  }
  return request.get<Api.Genealogy.ProjectInfo>({
    url: `/api/genealogy/${id}/project`
  })
}

/** 是否已在项目启动页显式创建（推进内容编排前校验） */
export function fetchIsProjectInitialized(id: number) {
  if (isWorkflowMockEnabled()) {
    return Promise.resolve(mockIsProjectInitialized(id))
  }
  return request.get<boolean>({
    url: `/api/genealogy/${id}/project/initialized`
  })
}

export function fetchSaveGenealogyProject(id: number, data: Api.Genealogy.ProjectInfo) {
  if (isWorkflowMockEnabled()) {
    return mockSaveProject(id, data)
  }
  return request.put<Api.Genealogy.ProjectInfo>({
    url: `/api/genealogy/${id}/project`,
    params: data
  })
}

/** @deprecated 请使用 @/api/subscription；保留兼容旧引用 */
export { fetchSubscriptionSummary } from './subscription'
