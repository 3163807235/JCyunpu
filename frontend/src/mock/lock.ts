/**
 * 协作锁 Mock（内存）；对齐产品 §1.6
 */

const delay = (ms = 80) => new Promise((r) => setTimeout(r, ms))
const TTL_MS = 90_000

type Entry = Api.Lock.Holder & { expireMs: number }

const store = new Map<string, Entry>()

function keyOf(p: Api.Lock.LockParams) {
  return `${p.resourceType}:${p.resourceId}`
}

function nowIso() {
  return new Date().toISOString().slice(0, 19).replace('T', ' ')
}

function purge(k: string) {
  const e = store.get(k)
  if (e && e.expireMs < Date.now()) store.delete(k)
}

function toHolder(e: Entry, me = true): Api.Lock.Holder {
  return {
    genealogyId: e.genealogyId,
    resourceType: e.resourceType,
    resourceId: e.resourceId,
    userId: e.userId,
    userName: e.userName,
    acquiredAt: e.acquiredAt,
    expireAt: e.expireAt,
    heldByMe: me
  }
}

export async function mockAcquireLock(params: Api.Lock.LockParams): Promise<Api.Lock.Holder> {
  await delay()
  const k = keyOf(params)
  purge(k)
  const cur = store.get(k)
  const me = 10001
  if (cur && cur.userId !== me) {
    throw Object.assign(new Error(`「${cur.userName}」正在编辑，请稍后再试`), { code: 60001 })
  }
  const acquiredAt = cur?.acquiredAt || nowIso()
  const expireAt = new Date(Date.now() + TTL_MS).toISOString().slice(0, 19).replace('T', ' ')
  const entry: Entry = {
    genealogyId: params.genealogyId,
    resourceType: params.resourceType,
    resourceId: params.resourceId,
    userId: me,
    userName: '当前用户',
    acquiredAt,
    expireAt,
    heldByMe: true,
    expireMs: Date.now() + TTL_MS
  }
  store.set(k, entry)
  return toHolder(entry)
}

export async function mockHeartbeatLock(params: Api.Lock.LockParams): Promise<Api.Lock.Holder> {
  await delay()
  const k = keyOf(params)
  purge(k)
  const cur = store.get(k)
  if (!cur) throw Object.assign(new Error('锁已失效，请重新进入编辑'), { code: 60003 })
  if (cur.userId !== 10001) {
    throw Object.assign(new Error(`「${cur.userName}」正在编辑，请稍后再试`), { code: 60001 })
  }
  cur.expireMs = Date.now() + TTL_MS
  cur.expireAt = new Date(cur.expireMs).toISOString().slice(0, 19).replace('T', ' ')
  return toHolder(cur)
}

export async function mockReleaseLock(params: Api.Lock.LockParams): Promise<void> {
  await delay()
  const k = keyOf(params)
  const cur = store.get(k)
  if (!cur) return
  if (cur.userId !== 10001) throw new Error('仅持锁人可释放编辑锁')
  store.delete(k)
}

export async function mockForceReleaseLock(params: Api.Lock.LockParams): Promise<Api.Lock.Holder> {
  await delay()
  store.delete(keyOf(params))
  return mockAcquireLock(params)
}

export async function mockGetLockStatus(
  params: Api.Lock.LockParams
): Promise<Api.Lock.Holder | null> {
  await delay()
  const k = keyOf(params)
  purge(k)
  const cur = store.get(k)
  return cur ? toHolder(cur, cur.userId === 10001) : null
}
