import request from '@/utils/http'
import { isAttachmentMockEnabled } from '@/mock/auth'
import {
  mockGetAttachment,
  mockListAttachments,
  mockPurgeAttachment,
  mockRestoreAttachment,
  mockSoftDeleteAttachment,
  mockUploadAttachment,
  MAX_ATTACHMENT_BYTES,
  formatFileSize
} from '@/mock/attachment'

export { MAX_ATTACHMENT_BYTES, formatFileSize }

export function fetchAttachmentList(params: Api.Attachment.ListParams) {
  if (isAttachmentMockEnabled()) {
    return mockListAttachments(params)
  }
  return request.get<Api.Common.PaginatedResponse<Api.Attachment.Item>>({
    url: `/api/genealogy/${params.genealogyId}/attachments`,
    params: {
      current: params.current,
      size: params.size,
      keyword: params.keyword,
      attachmentType: params.attachmentType || undefined,
      fileType: params.fileType || undefined,
      scope: params.scope || 'active'
    }
  })
}

/** 申请上传凭证（OpenAPI §8 upload-token） */
export function fetchAttachmentUploadToken(
  genealogyId: number,
  body: {
    fileName: string
    fileSize: number
    mimeType?: string
    attachmentType: Api.Attachment.AttachmentType
    projectId?: number | null
    bindPersonId?: number | null
  }
) {
  if (isAttachmentMockEnabled()) {
    return Promise.resolve({
      uploadUrl: '',
      objectKey: `mock://${genealogyId}/${Date.now()}`,
      expiresIn: 600,
      headers: {} as Record<string, string>,
      method: 'PUT' as const
    })
  }
  return request.post<{
    uploadUrl: string
    objectKey: string
    expiresIn: number
    headers?: Record<string, string>
    method?: string
  }>({
    url: `/api/genealogy/${genealogyId}/attachments/upload-token`,
    params: body
  })
}

/** 确认入库写元数据 */
export function fetchConfirmAttachment(
  genealogyId: number,
  body: {
    objectKey: string
    fileName: string
    fileSize: number
    fileExt?: string
    mimeType?: string
    attachmentType: Api.Attachment.AttachmentType
    projectId?: number | null
    bindPersonId?: number | null
    thumbnailPath?: string
  }
) {
  if (isAttachmentMockEnabled()) {
    return mockUploadAttachment(
      {
        genealogyId,
        attachmentType: body.attachmentType,
        projectId: body.projectId,
        bindPersonId: body.bindPersonId,
        fileName: body.fileName,
        fileExt: body.fileExt || '',
        fileSize: body.fileSize,
        mimeType: body.mimeType,
        thumbnailPath: body.thumbnailPath
      },
      { userId: 0, name: '' }
    )
  }
  return request.post<Api.Attachment.Item>({
    url: `/api/genealogy/${genealogyId}/attachments/confirm`,
    params: body
  })
}

/**
 * 真实上传：拿凭证 → PUT/POST 文件 → confirm
 * Mock：仍走本地 mockUploadAttachment
 */
export async function fetchUploadAttachment(
  params: Api.Attachment.UploadParams,
  uploader: { userId: number; name: string },
  file?: File | Blob
) {
  if (isAttachmentMockEnabled()) {
    return mockUploadAttachment(params, uploader)
  }
  if (!file) {
    throw new Error('请选择要上传的文件')
  }
  const token = await fetchAttachmentUploadToken(params.genealogyId, {
    fileName: params.fileName,
    fileSize: params.fileSize,
    mimeType: params.mimeType,
    attachmentType: params.attachmentType,
    projectId: params.projectId,
    bindPersonId: params.bindPersonId
  })
  const headers: Record<string, string> = { ...(token.headers || {}) }
  // local 模式 uploadUrl 为本服务相对路径，需带 Authorization（由 axios 代理）
  const isRelative = token.uploadUrl.startsWith('/')
  if (isRelative) {
    await request.request({
      url: token.uploadUrl,
      method: (token.method || 'PUT').toLowerCase(),
      data: file,
      headers: {
        ...headers,
        'Content-Type': headers['Content-Type'] || params.mimeType || 'application/octet-stream'
      }
    })
  } else {
    const res = await fetch(token.uploadUrl, {
      method: token.method || 'PUT',
      headers,
      body: file
    })
    if (!res.ok) {
      throw new Error(`对象存储上传失败（${res.status}）`)
    }
  }
  return fetchConfirmAttachment(params.genealogyId, {
    objectKey: token.objectKey,
    fileName: params.fileName,
    fileSize: params.fileSize,
    fileExt: params.fileExt,
    mimeType: params.mimeType,
    attachmentType: params.attachmentType,
    projectId: params.projectId,
    bindPersonId: params.bindPersonId,
    thumbnailPath: params.thumbnailPath
  })
}

export function fetchSoftDeleteAttachment(id: number, genealogyId?: number) {
  if (isAttachmentMockEnabled()) {
    return mockSoftDeleteAttachment(id)
  }
  if (!genealogyId) throw new Error('缺少 genealogyId')
  return request.del<void>({
    url: `/api/genealogy/${genealogyId}/attachments/${id}`
  })
}

export function fetchRestoreAttachment(id: number, genealogyId?: number) {
  if (isAttachmentMockEnabled()) {
    return mockRestoreAttachment(id)
  }
  if (!genealogyId) throw new Error('缺少 genealogyId')
  return request.post<void>({
    url: `/api/genealogy/${genealogyId}/attachments/${id}/restore`
  })
}

export function fetchPurgeAttachment(id: number, genealogyId?: number) {
  if (isAttachmentMockEnabled()) {
    return mockPurgeAttachment(id)
  }
  if (!genealogyId) throw new Error('缺少 genealogyId')
  return request.del<void>({
    url: `/api/genealogy/${genealogyId}/attachments/${id}/purge`
  })
}

export function fetchAttachmentDetail(id: number, genealogyId?: number) {
  if (isAttachmentMockEnabled()) {
    return mockGetAttachment(id)
  }
  if (!genealogyId) throw new Error('缺少 genealogyId')
  return request.get<Api.Attachment.Item>({
    url: `/api/genealogy/${genealogyId}/attachments/${id}`
  })
}
