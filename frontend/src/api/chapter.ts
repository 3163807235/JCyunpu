import request from '@/utils/http'

/**
 * 谱书章节 · OpenAPI §7（真实后端）
 * 类型文案见 @/constants/chapter
 */

export function fetchChapterList(genealogyId: number) {
  return request.get<Api.Chapter.Item[]>({
    url: `/api/genealogy/${genealogyId}/chapters`
  })
}

export function fetchCreateChapter(genealogyId: number, params: Api.Chapter.FormParams) {
  return request.post<Api.Chapter.Item>({
    url: `/api/genealogy/${genealogyId}/chapters`,
    params
  })
}

export function fetchUpdateChapter(
  id: number,
  params: Partial<Api.Chapter.FormParams> & { sortOrder?: number }
) {
  return request.put<Api.Chapter.Item>({
    url: `/api/chapters/${id}`,
    params
  })
}

export function fetchDeleteChapter(id: number) {
  return request.del<void>({
    url: `/api/chapters/${id}`
  })
}

export function fetchReorderChapters(genealogyId: number, orderedIds: number[]) {
  return request.post<Api.Chapter.Item[]>({
    url: `/api/genealogy/${genealogyId}/chapters/reorder`,
    params: { orderedIds }
  })
}
