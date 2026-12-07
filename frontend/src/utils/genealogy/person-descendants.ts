import { FATHER_REL_TYPES } from '@/mock/relationship'

/** 用于世系环路判断：父/母类边下的全部子孙（含旁系嗣父等） */
const PARENT_REL_TYPES: Api.Relationship.RelType[] = [
  ...FATHER_REL_TYPES,
  'mother'
]

/**
 * 收集某人的全部子孙 id（不含本人）。
 * 边约定：from=子，to=父/母。
 */
export function collectDescendantIds(
  personId: number,
  relations: Api.Relationship.Item[]
): Set<number> {
  const childrenOf = new Map<number, number[]>()
  for (const r of relations) {
    if (!PARENT_REL_TYPES.includes(r.relType)) continue
    const list = childrenOf.get(r.toPersonId) || []
    list.push(r.fromPersonId)
    childrenOf.set(r.toPersonId, list)
  }
  const out = new Set<number>()
  const queue = [...(childrenOf.get(personId) || [])]
  while (queue.length) {
    const id = queue.pop()!
    if (out.has(id)) continue
    out.add(id)
    const kids = childrenOf.get(id)
    if (kids) queue.push(...kids)
  }
  return out
}

/** 是否可将 candidateId 设为 personId 的生父（不可是本人或子孙） */
export function canBeFatherOf(
  personId: number,
  candidateId: number,
  relations: Api.Relationship.Item[]
): boolean {
  if (personId === candidateId) return false
  return !collectDescendantIds(personId, relations).has(candidateId)
}

/** 尚无父系边 → 结构树顶端（可向上加父） */
export function isLineageApex(
  personId: number,
  relations: Api.Relationship.Item[]
): boolean {
  return !relations.some(
    (r) => r.fromPersonId === personId && FATHER_REL_TYPES.includes(r.relType)
  )
}
