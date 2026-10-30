import request from '@/utils/http'
import { isLockMockEnabled } from '@/mock/auth'
import {
  mockAcquireLock,
  mockForceReleaseLock,
  mockGetLockStatus,
  mockHeartbeatLock,
  mockReleaseLock
} from '@/mock/lock'

/** 协作编辑锁 · 产品 §1.6 / OpenAPI §11；Redis；分开关 VITE_USE_LOCK_MOCK */

/** 锁冲突由业务侧 MessageBox 提示，关闭 HTTP 默认轻提示，避免双提示 */
const silent = { showErrorMessage: false as const }

export function fetchAcquireLock(params: Api.Lock.LockParams) {
  if (isLockMockEnabled()) return mockAcquireLock(params)
  return request.post<Api.Lock.Holder>({
    url: '/api/locks/acquire',
    params,
    ...silent
  })
}

export function fetchHeartbeatLock(params: Api.Lock.LockParams) {
  if (isLockMockEnabled()) return mockHeartbeatLock(params)
  return request.post<Api.Lock.Holder>({
    url: '/api/locks/heartbeat',
    params,
    ...silent
  })
}

export function fetchReleaseLock(params: Api.Lock.LockParams) {
  if (isLockMockEnabled()) return mockReleaseLock(params)
  return request.post<void>({
    url: '/api/locks/release',
    params,
    ...silent
  })
}

export function fetchForceReleaseLock(params: Api.Lock.LockParams) {
  if (isLockMockEnabled()) return mockForceReleaseLock(params)
  return request.post<Api.Lock.Holder>({
    url: '/api/locks/force-release',
    params,
    ...silent
  })
}

export function fetchLockStatus(params: Api.Lock.LockParams) {
  if (isLockMockEnabled()) return mockGetLockStatus(params)
  return request.get<Api.Lock.Holder | null>({
    url: '/api/locks',
    params,
    ...silent
  })
}
