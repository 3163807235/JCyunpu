/**
 * 人物删除前置校验 · 产品 §3.4 人员列表
 * 有子女 / 配偶 / 其他亲属关联时禁止移入回收站
 */

const PARENT_REL_TYPES = new Set([
  'father',
  'sifu',
  'jiantiao',
  'jifu',
  'yifu',
  'mother'
])

const SPOUSE_REL_TYPES = new Set(['spouse', 'zhuixu'])

/** 返回不可删除原因；可删则 null */
export function getPersonDeleteBlockReason(
  personId: number,
  relations: Api.Relationship.Item[]
): string | null {
  const linked = relations.filter(
    (r) => !r.deletedAt && (r.fromPersonId === personId || r.toPersonId === personId)
  )
  if (!linked.length) return null

  const hasChildren = linked.some(
    (r) => r.toPersonId === personId && PARENT_REL_TYPES.has(r.relType)
  )
  const hasSpouse = linked.some((r) => SPOUSE_REL_TYPES.has(r.relType))

  if (hasChildren && hasSpouse) {
    return '该人物尚有子女与配偶信息，请先解除全部关联后再删除'
  }
  if (hasChildren) {
    return '该人物尚有子女节点，无法删除；请先处理子节点'
  }
  if (hasSpouse) {
    return '该人物尚有配偶辅助信息，无法删除；请先解除配偶关联'
  }
  return '该人物仍有亲属关联，请先解除全部关联后再删除'
}

export function canSoftDeletePerson(
  personId: number,
  relations: Api.Relationship.Item[]
): boolean {
  return getPersonDeleteBlockReason(personId, relations) == null
}
