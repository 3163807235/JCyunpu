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

export function fetchPendingReview(genealogyId: number) {
  if (isWorkflowMockEnabled()) return mockListPendingReview(genealogyId)
  throw new Error('待审列表接口尚未对接')
}

export function fetchDoubtList(genealogyId: number) {
  if (isWorkflowMockEnabled()) return mockListDoubtItems(genealogyId)
  throw new Error('疑点台账接口尚未对接')
}

export function fetchReviewState(genealogyId: number) {
  if (isWorkflowMockEnabled()) return mockGetReviewState(genealogyId)
  throw new Error('审核状态接口尚未对接')
}

export function fetchReviewPerson(
  genealogyId: number,
  personId: number,
  status: Api.Person.ReviewStatus,
  note?: string
) {
  if (isWorkflowMockEnabled()) return mockReviewPerson(genealogyId, personId, status, note)
  throw new Error('审核人物接口尚未对接')
}

export function fetchResolveDoubt(
  genealogyId: number,
  personId: number,
  pass: boolean,
  note: string
) {
  if (isWorkflowMockEnabled()) return mockResolveDoubt(genealogyId, personId, pass, note)
  throw new Error('疑点处理接口尚未对接')
}

export function fetchFinalPass(genealogyId: number) {
  if (isWorkflowMockEnabled()) return mockFinalPass(genealogyId)
  throw new Error('终审放行接口尚未对接')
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

export function fetchSetLayoutType(genealogyId: number, layoutType: Api.Layout.LayoutType) {
  if (isWorkflowMockEnabled()) return mockSetLayoutType(genealogyId, layoutType)
  throw new Error('设置版式接口尚未对接')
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

export async function fetchCreatePdfJob(genealogyId: number) {
  if (isArchiveMockEnabled()) return mockCreatePdfJob(genealogyId)
  const projectId = await resolveActiveProjectId(genealogyId)
  const job = await request.post<Api.Layout.PdfJob>({
    url: `/api/genealogy/${genealogyId}/projects/${projectId}/pdf`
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

export function fetchDiejiPreview(genealogyId: number) {
  if (isWorkflowMockEnabled()) return mockDiejiPreview(genealogyId)
  throw new Error('牒记预览接口尚未对接')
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

/** 客户端预检；关 Mock 时交由服务端门禁，避免读本地假状态 */
export function checkAdvanceToLayout(genealogyId: number, mode: Api.Genealogy.Mode) {
  if (!isWorkflowMockEnabled()) return null
  return canAdvanceToLayout(genealogyId, mode)
}

export function checkAdvanceToArchive(genealogyId: number) {
  if (!isWorkflowMockEnabled()) return null
  return canAdvanceToArchive(genealogyId)
}
