import request from '@/utils/http'
import { isArchiveMockEnabled, isWorkflowMockEnabled } from '@/mock/auth'
import {
  mockCreatePdfJob,
  mockDiejiPreview,
  mockFinalPass,
  mockGetLayoutState,
  mockGetReviewState,
  mockListDoubtItems,
  mockListPendingReview,
  mockDeleteArchivedProject,
  mockListSnapshots,
  mockLockLayout,
  mockPublishArchive,
  mockResolveDoubt,
  mockReviewPerson,
  mockSetLayoutType,
  mockUnlockLayout,
  canAdvanceToArchive,
  canAdvanceToLayout
} from '@/mock/workflow'

async function resolveActiveProjectId(genealogyId: number): Promise<number> {
  const list = await request.get<Array<{ id: number; archived?: boolean }>>({
    url: `/api/genealogy/${genealogyId}/projects`
  })
  const active = (list || []).find((x) => !x.archived) || list?.[0]
  if (!active?.id) throw new Error('请先创建修谱项目')
  return active.id
}

export async function fetchPendingReview(genealogyId: number) {
  if (isWorkflowMockEnabled()) return mockListPendingReview(genealogyId)
  const projectId = await resolveActiveProjectId(genealogyId)
  return request.get<Api.Review.PendingItem[]>({
    url: `/api/genealogy/${genealogyId}/projects/${projectId}/review/pending`
  })
}

export async function fetchDoubtList(genealogyId: number) {
  if (isWorkflowMockEnabled()) return mockListDoubtItems(genealogyId)
  const projectId = await resolveActiveProjectId(genealogyId)
  return request.get<Api.Review.DoubtItem[]>({
    url: `/api/genealogy/${genealogyId}/projects/${projectId}/review/doubts`
  })
}

export async function fetchReviewState(genealogyId: number) {
  if (isWorkflowMockEnabled()) return mockGetReviewState(genealogyId)
  const projectId = await resolveActiveProjectId(genealogyId)
  return request.get<{
    finalPassed: boolean
    finalPassedAt?: string
    logs: Api.Review.LogItem[]
  }>({
    url: `/api/genealogy/${genealogyId}/projects/${projectId}/review/state`
  })
}

export async function fetchReviewPerson(
  genealogyId: number,
  personId: number,
  status: Api.Person.ReviewStatus,
  note?: string
) {
  if (isWorkflowMockEnabled()) return mockReviewPerson(genealogyId, personId, status, note)
  const projectId = await resolveActiveProjectId(genealogyId)
  return request.post<void>({
    url: `/api/genealogy/${genealogyId}/projects/${projectId}/review/persons/${personId}`,
    data: { status, note: note || '' }
  })
}

export async function fetchResolveDoubt(
  genealogyId: number,
  personId: number,
  pass: boolean,
  note: string
) {
  if (isWorkflowMockEnabled()) return mockResolveDoubt(genealogyId, personId, pass, note)
  const projectId = await resolveActiveProjectId(genealogyId)
  return request.post<void>({
    url: `/api/genealogy/${genealogyId}/projects/${projectId}/review/doubts/${personId}/resolve`,
    data: { pass, note }
  })
}

export async function fetchFinalPass(genealogyId: number) {
  if (isWorkflowMockEnabled()) return mockFinalPass(genealogyId)
  const projectId = await resolveActiveProjectId(genealogyId)
  return request.post<{
    finalPassed: boolean
    finalPassedAt?: string
    logs: Api.Review.LogItem[]
  }>({
    url: `/api/genealogy/${genealogyId}/projects/${projectId}/review/final-pass`
  })
}

export function fetchLayoutState(genealogyId: number) {
  if (isWorkflowMockEnabled()) return mockGetLayoutState(genealogyId)
  return Promise.all([
    request.get<Api.Genealogy.ProjectInfo>({ url: `/api/genealogy/${genealogyId}/project` }),
    isArchiveMockEnabled()
      ? Promise.resolve([] as Api.Layout.PdfJob[])
      : request.get<Api.Layout.PdfJob[]>({ url: `/api/genealogy/${genealogyId}/pdf-jobs` })
  ]).then(([p, jobs]) => ({
    layoutType: (p.layoutType as Api.Layout.LayoutType) || 'dieji',
    locked: !!p.layoutLocked,
    pageCount: 0,
    pdfJobs: (jobs || []).map((j: any) => ({
      id: j.id,
      genealogyId: j.genealogyId ?? genealogyId,
      status: j.status,
      progress: j.progress ?? 0,
      downloadUrl: j.downloadUrl,
      createdAt: j.createdAt,
      finishedAt: j.finishedAt
    })) as Api.Layout.PdfJob[]
  }))
}

export async function fetchSetLayoutType(genealogyId: number, layoutType: Api.Layout.LayoutType) {
  if (isWorkflowMockEnabled()) return mockSetLayoutType(genealogyId, layoutType)
  const projectId = await resolveActiveProjectId(genealogyId)
  await request.put({
    url: `/api/genealogy/${genealogyId}/projects/${projectId}/layout/type`,
    data: { layoutType }
  })
}

/** 保存成册版式参数 · layout_config.volume */
export async function fetchSaveVolumeConfig(
  genealogyId: number,
  volumeConfig: Api.Layout.VolumeConfig
) {
  // 避免 Vue Proxy / 缺字段导致 PUT body 变成 {}，后端会静默落成默认值
  const payload = JSON.parse(JSON.stringify(volumeConfig || {})) as Api.Layout.VolumeConfig
  if (!payload || (payload.paper == null && payload.margin == null && payload.geometryUnit == null)) {
    throw new Error('版式参数为空，无法保存')
  }
  if (isWorkflowMockEnabled()) {
    return { volumeConfig: payload } as Api.Genealogy.ProjectInfo
  }
  const projectId = await resolveActiveProjectId(genealogyId)
  return request.put<Api.Genealogy.ProjectInfo>({
    url: `/api/genealogy/${genealogyId}/projects/${projectId}/layout/volume`,
    data: payload
  })
}

export function fetchLockLayout(genealogyId: number) {
  if (isWorkflowMockEnabled()) return mockLockLayout(genealogyId)
  return request.get<{ id: number }[]>({ url: `/api/genealogy/${genealogyId}/projects` }).then(
    async (list) => {
      const active = (list || []).find((x: any) => !x.archived) || list?.[0]
      if (!active?.id) throw new Error('请先创建修谱项目')
      const item = await request.post<any>({
        url: `/api/genealogy/${genealogyId}/projects/${active.id}/layout/lock`
      })
      return {
        layoutType: (item.layoutType as Api.Layout.LayoutType) || 'dieji',
        locked: !!item.layoutLocked,
        pageCount: 0,
        pdfJobs: [] as Api.Layout.PdfJob[]
      }
    }
  )
}

export function fetchUnlockLayout(genealogyId: number) {
  if (isWorkflowMockEnabled()) return mockUnlockLayout(genealogyId)
  // 解锁通过回退至校对实现（产品 §1.4）
  throw new Error('请通过「回退至校对」解锁版式')
}

export async function fetchCreatePdfJob(
  genealogyId: number,
  payload?: {
    svgPages: string[]
    pageWidthPx?: number
    pageHeightPx?: number
  }
) {
  if (isArchiveMockEnabled()) return mockCreatePdfJob(genealogyId)
  const projectId = await resolveActiveProjectId(genealogyId)
  const job = await request.post<Api.Layout.PdfJob>({
    url: `/api/genealogy/${genealogyId}/projects/${projectId}/pdf`,
    params: payload || undefined,
    timeout: 600000
  })
  return {
    id: job.id,
    genealogyId: job.genealogyId ?? genealogyId,
    status: job.status,
    progress: job.progress ?? 0,
    downloadUrl: job.downloadUrl,
    createdAt: job.createdAt,
    finishedAt: job.finishedAt
  } as Api.Layout.PdfJob
}

export async function fetchDiejiPreview(genealogyId: number) {
  if (isWorkflowMockEnabled()) return mockDiejiPreview(genealogyId)
  const projectId = await resolveActiveProjectId(genealogyId)
  return request.get<Api.Layout.DiejiEntry[]>({
    url: `/api/genealogy/${genealogyId}/projects/${projectId}/layout/dieji-preview`
  })
}

export function fetchSnapshots(genealogyId: number) {
  if (isArchiveMockEnabled()) return mockListSnapshots(genealogyId)
  return request.get<Api.Archive.Snapshot[]>({
    url: `/api/genealogy/${genealogyId}/versions`
  })
}

export async function fetchPublishArchive(
  genealogyId: number,
  privacy: Api.Genealogy.Privacy,
  genealogyName: string
) {
  if (isArchiveMockEnabled()) return mockPublishArchive(genealogyId, privacy, genealogyName)
  const projectId = await resolveActiveProjectId(genealogyId)
  void genealogyName
  return request.post<Api.Archive.Snapshot>({
    url: `/api/genealogy/${genealogyId}/projects/${projectId}/archive`,
    data: { privacy }
  })
}

/** 运营管理员强制删除已归档修谱项目（含快照）· 产品 §3.4 页面 09 例外 */
export async function fetchDeleteArchivedProject(genealogyId: number, projectId: number) {
  if (isArchiveMockEnabled()) return mockDeleteArchivedProject(genealogyId, projectId)
  return request.del<void>({
    url: `/api/genealogy/${genealogyId}/projects/${projectId}/archived`
  })
}

/** 简易模式：排版页确认纳入（清 layout_dirty + 批量 review 通过） */
export async function fetchConfirmDirty(genealogyId: number) {
  if (isWorkflowMockEnabled()) {
    const { markAllPersonsReviewed } = await import('@/mock/person')
    const { mockSetLayoutDirty } = await import('@/mock/genealogy')
    markAllPersonsReviewed(genealogyId)
    mockSetLayoutDirty(genealogyId, 0)
    return
  }
  const projectId = await resolveActiveProjectId(genealogyId)
  await request.post({
    url: `/api/genealogy/${genealogyId}/projects/${projectId}/layout/confirm-dirty`
  })
}

/** 客户端预检；关 Mock 时交由服务端门禁，避免读本地假状态 */
export function checkAdvanceToLayout(genealogyId: number, mode: Api.Genealogy.Mode) {
  if (!isWorkflowMockEnabled()) return null
  return canAdvanceToLayout(genealogyId, mode)
}

export function checkAdvanceToArchive(genealogyId: number) {
  if (!isWorkflowMockEnabled()) return null
  return canAdvanceToArchive(genealogyId)
}
