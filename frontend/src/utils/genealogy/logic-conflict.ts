/**
 * 逻辑冲突检测（前端 Mock / 本地预览）
 * 对齐产品 v3.1.6 §1.4 五维；规则与后端 LogicConflictService 同口径简化版
 */

const FATHER_TYPES = ['father', 'sifu', 'jiantiao', 'jifu', 'yifu'] as const
const PARENT_TYPES = [...FATHER_TYPES, 'mother'] as const
const SPOUSE_TYPES = ['spouse', 'zhuixu'] as const
const YEAR_RE = /(1[0-9]{3}|20[0-9]{2})/

export const LOGIC_CONFLICT_DIMENSION_LABEL: Record<Api.Review.LogicConflictDimension, string> = {
  era: '年代冲突',
  gap: '断代缺失',
  duplicate: '重复人物',
  relation: '关系异常',
  zibei: '字辈不匹配'
}

function extractYear(raw?: string | null): number | null {
  if (!raw?.trim()) return null
  let text = raw.trim()
  const sep = text.indexOf('｜')
  if (sep > 0) text = text.slice(0, sep)
  const m = text.match(YEAR_RE)
  return m ? Number(m[1]) : null
}

function displayName(p: Api.Person.Item) {
  return p.nameWei?.trim() || `人物#${p.id}`
}

function gen(p: Api.Person.Item) {
  return p.generation || 0
}

function item(
  dimension: Api.Review.LogicConflictDimension,
  key: string,
  title: string,
  detail: string,
  personIds: number[]
): Api.Review.LogicConflictItem {
  return { key, dimension, title, detail, status: 'open', personIds }
}

function detectEra(
  persons: Api.Person.Item[],
  relations: Api.Relationship.Item[],
  byId: Map<number, Api.Person.Item>
) {
  const out: Api.Review.LogicConflictItem[] = []
  for (const p of persons) {
    const birth = extractYear(p.birthDate)
    const death = extractYear(p.deathDate)
    if (birth != null && death != null && death < birth) {
      out.push(
        item(
          'era',
          `era-lifespan-${p.id}`,
          '生卒年矛盾',
          `${displayName(p)}：卒年（${death}）早于生年（${birth}）`,
          [p.id]
        )
      )
    }
  }
  for (const r of relations) {
    if (!(FATHER_TYPES as readonly string[]).includes(r.relType)) continue
    const child = byId.get(r.fromPersonId)
    const father = byId.get(r.toPersonId)
    if (!child || !father) continue
    const childBirth = extractYear(child.birthDate)
    const fatherBirth = extractYear(father.birthDate)
    if (childBirth == null || fatherBirth == null) continue
    if (fatherBirth >= childBirth) {
      out.push(
        item(
          'era',
          `era-father-age-${child.id}-${father.id}`,
          '父龄与子女矛盾',
          `${displayName(father)}（生 ${fatherBirth}）不早于子女 ${displayName(child)}（生 ${childBirth}）`,
          [father.id, child.id]
        )
      )
    }
  }
  return out
}

function detectGap(
  persons: Api.Person.Item[],
  relations: Api.Relationship.Item[],
  byId: Map<number, Api.Person.Item>
) {
  const out: Api.Review.LogicConflictItem[] = []
  const hasFather = new Set<number>()
  for (const r of relations) {
    if (!(FATHER_TYPES as readonly string[]).includes(r.relType)) continue
    hasFather.add(r.fromPersonId)
    const child = byId.get(r.fromPersonId)
    const father = byId.get(r.toPersonId)
    if (!child || !father) continue
    const cg = gen(child)
    const fg = gen(father)
    if (cg > 0 && fg > 0 && cg !== fg + 1) {
      out.push(
        item(
          'gap',
          `gap-jump-${child.id}-${father.id}`,
          '世代跳跃',
          `${displayName(father)}（第${fg}世）与子女 ${displayName(child)}（第${cg}世）相差 ${Math.abs(cg - fg)} 世`,
          [father.id, child.id]
        )
      )
    }
  }
  for (const p of persons) {
    const g = gen(p)
    if (g > 1 && !hasFather.has(p.id)) {
      out.push(
        item(
          'gap',
          `gap-nofather-${p.id}`,
          '关键人物无父关系',
          `${displayName(p)}（第${g}世）未绑定生父/嗣父等父系关系`,
          [p.id]
        )
      )
    }
  }
  return out
}

function detectDuplicates(persons: Api.Person.Item[]) {
  const out: Api.Review.LogicConflictItem[] = []
  const groups = new Map<string, Api.Person.Item[]>()
  for (const p of persons) {
    const name = p.nameWei?.trim()
    if (!name) continue
    const key = `${name}#${gen(p)}`
    const list = groups.get(key) || []
    list.push(p)
    groups.set(key, list)
  }
  for (const group of groups.values()) {
    if (group.length < 2) continue
    for (let i = 0; i < group.length; i++) {
      for (let j = i + 1; j < group.length; j++) {
        const a = group[i]
        const b = group[j]
        const ya = extractYear(a.birthDate)
        const yb = extractYear(b.birthDate)
        const similar =
          ya == null || yb == null ? true : Math.abs(ya - yb) <= 2
        if (!similar) continue
        const idLo = Math.min(a.id, b.id)
        const idHi = Math.max(a.id, b.id)
        const hint =
          ya == null && yb == null
            ? '（生年均缺）'
            : ya != null && yb != null
              ? `（生年 ${ya} / ${yb}）`
              : '（一方生年缺失）'
        out.push(
          item(
            'duplicate',
            `dup-${idLo}-${idHi}`,
            '疑似重复人物',
            `${displayName(a)} 与 ${displayName(b)}：同名同世代${hint}`,
            [a.id, b.id]
          )
        )
      }
    }
  }
  return out
}

function isDirectBlood(
  a: number,
  b: number,
  relations: Api.Relationship.Item[]
) {
  return relations.some((r) => {
    if (!(PARENT_TYPES as readonly string[]).includes(r.relType)) return false
    return (
      (r.fromPersonId === a && r.toPersonId === b) ||
      (r.fromPersonId === b && r.toPersonId === a)
    )
  })
}

function detectRelation(
  persons: Api.Person.Item[],
  relations: Api.Relationship.Item[],
  byId: Map<number, Api.Person.Item>
) {
  const out: Api.Review.LogicConflictItem[] = []
  const fathersByChild = new Map<number, Api.Relationship.Item[]>()

  for (const r of relations) {
    if ((FATHER_TYPES as readonly string[]).includes(r.relType)) {
      const list = fathersByChild.get(r.fromPersonId) || []
      list.push(r)
      fathersByChild.set(r.fromPersonId, list)
      const father = byId.get(r.toPersonId)
      const child = byId.get(r.fromPersonId)
      if (father?.gender === 2) {
        out.push(
          item(
            'relation',
            `rel-father-gender-${r.id}`,
            '性别与关系冲突',
            `${displayName(father)} 性别为女，却作为 ${child ? displayName(child) : '某人'} 的父系（${r.relType}）`,
            child ? [father.id, child.id] : [father.id]
          )
        )
      }
    }
    if (r.relType === 'mother') {
      const mother = byId.get(r.toPersonId)
      const child = byId.get(r.fromPersonId)
      if (mother?.gender === 1) {
        out.push(
          item(
            'relation',
            `rel-mother-gender-${r.id}`,
            '性别与关系冲突',
            `${displayName(mother)} 性别为男，却作为 ${child ? displayName(child) : '某人'} 的生母`,
            child ? [mother.id, child.id] : [mother.id]
          )
        )
      }
    }
  }

  for (const [childId, list] of fathersByChild) {
    if (list.length < 2) continue
    const child = byId.get(childId)
    if (!child) continue
    const names: string[] = []
    const ids = [child.id]
    for (const r of list) {
      const f = byId.get(r.toPersonId)
      if (f) {
        names.push(`${displayName(f)}(${r.relType})`)
        ids.push(f.id)
      }
    }
    out.push(
      item(
        'relation',
        `rel-multi-father-${child.id}`,
        '多人同时为父系',
        `${displayName(child)} 同时挂有 ${list.length} 条父系：${names.join('、')}`,
        ids
      )
    )
  }

  const seen = new Set<string>()
  for (const r of relations) {
    if (!(SPOUSE_TYPES as readonly string[]).includes(r.relType)) continue
    const pairKey = `${Math.min(r.fromPersonId, r.toPersonId)}-${Math.max(r.fromPersonId, r.toPersonId)}`
    if (seen.has(pairKey)) continue
    seen.add(pairKey)
    if (!isDirectBlood(r.fromPersonId, r.toPersonId, relations)) continue
    const pa = byId.get(r.fromPersonId)
    const pb = byId.get(r.toPersonId)
    out.push(
      item(
        'relation',
        `rel-spouse-blood-${pairKey}`,
        '配偶为直系血亲',
        `${pa ? displayName(pa) : `人物${r.fromPersonId}`} 与 ${pb ? displayName(pb) : `人物${r.toPersonId}`} 存在配偶关系，且互为父母/子女`,
        [r.fromPersonId, r.toPersonId]
      )
    )
  }
  return out
}

function detectZibei(
  persons: Api.Person.Item[],
  poem: string,
  startGen: number
) {
  const out: Api.Review.LogicConflictItem[] = []
  const clean = (poem || '').replace(/\s+/g, '')
  if (!clean) return out
  for (const p of persons) {
    const zibei = p.zibei?.trim()
    if (!zibei) continue
    const generation = gen(p)
    const idx = generation - startGen
    if (idx < 0 || idx >= clean.length) {
      out.push(
        item(
          'zibei',
          `zibei-oor-${p.id}`,
          '字辈世代超出派语',
          `${displayName(p)}（第${generation}世）字辈「${zibei}」超出字辈诗范围（起始第${startGen}世，共 ${clean.length} 字）`,
          [p.id]
        )
      )
      continue
    }
    const expected = clean[idx]
    if (expected !== zibei) {
      out.push(
        item(
          'zibei',
          `zibei-mismatch-${p.id}`,
          '字辈与派语不匹配',
          `${displayName(p)}（第${generation}世）字辈「${zibei}」，派语对应「${expected}」`,
          [p.id]
        )
      )
    }
  }
  return out
}

/** 同步计算全量冲突（不含状态合并） */
export function detectLogicConflicts(
  persons: Api.Person.Item[],
  relations: Api.Relationship.Item[],
  generationConfig?: Api.Genealogy.GenerationConfig | null
): Api.Review.LogicConflictItem[] {
  const byId = new Map(persons.map((p) => [p.id, p]))
  const items = [
    ...detectEra(persons, relations, byId),
    ...detectGap(persons, relations, byId),
    ...detectDuplicates(persons),
    ...detectRelation(persons, relations, byId),
    ...detectZibei(persons, generationConfig?.poem || '', generationConfig?.startGen ?? 1)
  ]
  return items.sort((a, b) => a.dimension.localeCompare(b.dimension) || a.key.localeCompare(b.key))
}

export function summarizeLogicConflicts(
  genealogyId: number,
  items: Api.Review.LogicConflictItem[]
): Api.Review.LogicConflictList {
  let openCount = 0
  let ackedCount = 0
  let doubtCount = 0
  for (const item of items) {
    if (item.status === 'acked') ackedCount++
    else if (item.status === 'doubt') doubtCount++
    else openCount++
  }
  return {
    genealogyId,
    total: items.length,
    openCount,
    ackedCount,
    doubtCount,
    blocksFinalPass: false,
    items
  }
}
