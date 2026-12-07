/**
 * 逻辑冲突检测 Mock · 产品 §1.4
 * 检测用人物/关系/字辈本地数据；状态存 localStorage
 */

import { readPersonsSync, mockGetGenerationConfig } from './person'
import { readRelationsSync } from './relationship'
import {
  detectLogicConflicts,
  summarizeLogicConflicts
} from '@/utils/genealogy/logic-conflict'

const STATE_KEY = 'jcyunpu_mock_logic_conflict_states'
const delay = (ms = 180) => new Promise((resolve) => setTimeout(resolve, ms))

type StateMap = Record<number, Record<string, Api.Review.LogicConflictStatus>>

function readStateMap(): StateMap {
  try {
    const raw = localStorage.getItem(STATE_KEY)
    return raw ? (JSON.parse(raw) as StateMap) : {}
  } catch {
    return {}
  }
}

function writeStateMap(map: StateMap) {
  localStorage.setItem(STATE_KEY, JSON.stringify(map))
}

export async function mockListLogicConflicts(
  genealogyId: number
): Promise<Api.Review.LogicConflictList> {
  await delay()
  const persons = readPersonsSync(genealogyId).filter((p) => !p.deletedAt)
  const relations = readRelationsSync(genealogyId)
  const gen = mockGetGenerationConfig(genealogyId)
  const detected = detectLogicConflicts(persons, relations, await gen)
  const states = readStateMap()[genealogyId] || {}
  const items = detected.map((row) => ({
    ...row,
    status: states[row.key] || ('open' as const)
  }))
  return summarizeLogicConflicts(genealogyId, items)
}

export async function mockUpdateLogicConflictStatus(
  genealogyId: number,
  conflictKey: string,
  status: Api.Review.LogicConflictStatus
): Promise<Api.Review.LogicConflictItem> {
  await delay()
  const list = await mockListLogicConflicts(genealogyId)
  const target = list.items.find((i) => i.key === conflictKey)
  if (!target) throw new Error('未找到该冲突条目（可能数据已变更）')
  if (!['open', 'acked', 'doubt'].includes(status)) {
    throw new Error('状态仅支持 open / acked / doubt')
  }
  const map = readStateMap()
  const bucket = { ...(map[genealogyId] || {}) }
  if (status === 'open') delete bucket[conflictKey]
  else bucket[conflictKey] = status
  map[genealogyId] = bucket
  writeStateMap(map)
  return { ...target, status }
}
