/**
 * 寻根公开发现 Mock · 对齐 privacy_mode=3
 */

const delay = (ms = 280) => new Promise((resolve) => setTimeout(resolve, ms))

const MOCK_CARDS: Api.Explore.Card[] = [
  {
    id: 9001,
    name: '颍川陈氏家谱（示例）',
    surname: '陈',
    hallName: '颍川堂',
    ancestor: '陈寔',
    publicPersonCount: 2
  },
  {
    id: 9002,
    name: '太原王氏续修谱（示例）',
    surname: '王',
    hallName: '太原堂',
    ancestor: '王元',
    publicPersonCount: 1
  }
]

const MOCK_DETAIL: Record<number, Api.Explore.Detail> = {
  9001: {
    genealogy: {
      id: 9001,
      name: '颍川陈氏家谱（示例）',
      surname: '陈',
      hallName: '颍川堂',
      ancestor: '陈寔',
      privacy: 3
    },
    persons: [
      {
        id: 1,
        personNo: 'P001',
        generation: 1,
        nameWei: '陈寔',
        gender: 1,
        isAlive: 0,
        birthDate: '104-01-01',
        deathDate: '187-01-01',
        zibei: '仲弓'
      },
      {
        id: 2,
        personNo: 'P002',
        generation: 2,
        nameWei: '陈纪',
        gender: 1,
        isAlive: 0,
        birthDate: '129-01-01',
        deathDate: '199-01-01',
        zibei: '元方'
      }
    ],
    relations: [{ id: 1, fromPersonId: 2, toPersonId: 1, relType: 'father' }],
    readonly: true
  },
  9002: {
    genealogy: {
      id: 9002,
      name: '太原王氏续修谱（示例）',
      surname: '王',
      hallName: '太原堂',
      ancestor: '王元',
      privacy: 3
    },
    persons: [
      {
        id: 3,
        personNo: 'P001',
        generation: 1,
        nameWei: '王元',
        gender: 1,
        isAlive: 0,
        birthDate: '—',
        zibei: '—'
      }
    ],
    relations: [],
    readonly: true
  }
}

export async function mockListPublicGenealogies(params: Api.Explore.SearchParams) {
  await delay()
  const keyword = (params.keyword || '').trim()
  const surname = (params.surname || '').trim()
  let records = MOCK_CARDS
  if (surname) {
    records = records.filter((c) => c.surname === surname)
  }
  if (keyword) {
    records = records.filter(
      (c) =>
        c.name.includes(keyword) ||
        (c.surname || '').includes(keyword) ||
        (c.hallName || '').includes(keyword) ||
        (c.ancestor || '').includes(keyword)
    )
  }
  const current = params.current || 1
  const size = params.size || 12
  return {
    records,
    current,
    size,
    total: records.length
  } satisfies Api.Common.PaginatedResponse<Api.Explore.Card>
}

export async function mockGetPublicGenealogy(id: number) {
  await delay()
  const detail = MOCK_DETAIL[id]
  if (!detail) throw new Error('公开族谱不存在或未开放')
  return detail
}
