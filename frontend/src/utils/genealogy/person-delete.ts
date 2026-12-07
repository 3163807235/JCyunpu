/**
 * 人物删除前置校验 · 产品 §3.4 人员列表（v3.1.9 候选）
 * 仅有子节点时禁止移入回收站；仅有父/配偶等关联可删
 */

const PARENT_REL_TYPES = new Set([
  'father',
  'sifu',
  'jiantiao',
  'jifu',
  'yifu',
  'mother'
])

/** 返回不可删除原因；可删则 null */
export function getPersonDeleteBlockReason(
  personId: number,
  relations: Api.Relationship.Item[]
): string | null {
  const hasChildren = relations.some(
    (r) =>
      !r.deletedAt &&
      r.toPersonId === personId &&
      PARENT_REL_TYPES.has(r.relType)
  )
  if (hasChildren) {
    return '该人物尚有子女节点，无法删除；请先处理子节点'
  }
  return null
}

export function canSoftDeletePerson(
  personId: number,
  relations: Api.Relationship.Item[]
): boolean {
  return getPersonDeleteBlockReason(personId, relations) == null
}
