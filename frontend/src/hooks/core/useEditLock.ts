/**
 * 协作编辑锁 · 产品 §1.6
 * 进入编辑 acquire；每 30s heartbeat；离开 release
 * 冲突/失效统一走居中 MessageBox，不打 ElMessage 轻提示
 */
import { ElMessageBox } from 'element-plus'
import {
  fetchAcquireLock,
  fetchForceReleaseLock,
  fetchHeartbeatLock,
  fetchReleaseLock
} from '@/api/lock'

const HEARTBEAT_MS = 30_000

const boxOpts = {
  center: true,
  customClass: 'art-message-box'
} as const

export function useEditLock() {
  let timer: ReturnType<typeof setInterval> | null = null
  let active: Api.Lock.LockParams | null = null

  const stopHeartbeat = () => {
    if (timer) {
      clearInterval(timer)
      timer = null
    }
  }

  const startHeartbeat = (params: Api.Lock.LockParams) => {
    stopHeartbeat()
    timer = setInterval(async () => {
      if (!active) return
      try {
        await fetchHeartbeatLock(params)
      } catch (e: any) {
        stopHeartbeat()
        active = null
        try {
          await ElMessageBox.alert(e?.message || '编辑锁已失效，请重新打开后再编辑', '编辑锁失效', {
            type: 'warning',
            confirmButtonText: '知道了',
            ...boxOpts
          })
        } catch {
          /* 关闭提示 */
        }
      }
    }, HEARTBEAT_MS)
  }

  const acquire = async (params: Api.Lock.LockParams, opts?: { allowForce?: boolean }) => {
    try {
      const holder = await fetchAcquireLock(params)
      active = { ...params }
      startHeartbeat(params)
      return holder
    } catch (e: any) {
      const msg = e?.message || '无法获取编辑锁'
      if (opts?.allowForce && (e?.code === 60001 || String(msg).includes('正在编辑'))) {
        try {
          await ElMessageBox.confirm(`${msg}。是否以拥有者身份强制接管？`, '编辑锁冲突', {
            type: 'warning',
            confirmButtonText: '强制接管',
            cancelButtonText: '取消',
            ...boxOpts
          })
          const holder = await fetchForceReleaseLock(params)
          active = { ...params }
          startHeartbeat(params)
          return holder
        } catch (err: any) {
          if (err === 'cancel' || err === 'close') {
            // 用户取消接管：不抛业务冲突，由调用方静默返回
            throw Object.assign(new Error('cancel'), { code: 'LOCK_FORCE_CANCEL' })
          }
          throw err
        }
      }
      throw e
    }
  }

  const release = async () => {
    stopHeartbeat()
    const params = active
    active = null
    if (!params) return
    try {
      await fetchReleaseLock(params)
    } catch {
      /* 页面关闭时释锁失败可忽略，TTL 会回收 */
    }
  }

  return { acquire, release }
}
