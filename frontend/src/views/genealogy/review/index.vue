<!-- 校对 · v3.1.6 §3.4 页面 07 · 布局/分页对齐人员列表 -->
<template>
  <div class="genealogy-review art-full-height">
    <StageFlowActions v-if="!isSimple" class="shrink-0" :page-stage="3" />

    <div class="flex-cb flex-wrap gap-2 mb-3 shrink-0">
      <div class="flex items-center gap-2 flex-wrap">
        <ElTag :type="reviewState.finalPassed ? 'success' : 'warning'" size="small">
          {{ reviewState.finalPassed ? '已终审放行' : '未终审' }}
        </ElTag>
        <ElTag size="small" type="info">存疑 {{ doubtRatioText }}</ElTag>
        <ElTag
          v-if="conflictList.openCount > 0"
          size="small"
          type="warning"
          class="inline-flex items-center gap-1"
        >
          <ArtSvgIcon icon="ri:alert-line" class="text-sm" />
          逻辑冲突待处理 {{ conflictList.openCount }}
        </ElTag>
      </div>
      <div class="flex items-center gap-2">
        <button
          v-if="!isSimple"
          type="button"
          class="flex size-8 shrink-0 items-center justify-center rounded-md border-0 bg-g-300/55 text-g-700 cursor-pointer hover:bg-g-300 dark:bg-g-300/40"
          aria-label="刷新"
          @click="refreshList"
        >
          <ArtSvgIcon icon="ri:refresh-line" :class="{ 'animate-spin': refreshing }" />
        </button>
        <ElButton
          type="primary"
          :disabled="reviewState.finalPassed || isSimple"
          :loading="finalizing"
          v-ripple
          @click="onFinalPass"
        >
          终审放行
        </ElButton>
      </div>
    </div>

    <ElEmpty
      v-if="isSimple"
      class="mt-8"
      description="简易模式（快捷成谱）已跳过校对，请从内容编排推进至智能排版"
    />

    <ElCard v-else class="art-table-card review-main !mt-0" shadow="never">
      <ElTabs v-model="activeTab" class="review-tabs" @tab-change="onTabChange">
        <ElTabPane label="待审列表" name="pending">
          <div class="review-pane">
            <div class="review-pane__table">
              <ArtTable
                :loading="loading"
                :data="pendingPageRows"
                :columns="pendingColumns"
                :pagination="pendingPagination"
                :show-table-header="false"
                @pagination:size-change="onPendingSizeChange"
                @pagination:current-change="onPendingPageChange"
              />
            </div>
          </div>
        </ElTabPane>

        <ElTabPane label="疑点台账" name="doubts">
          <div class="review-pane">
            <ArtTableHeader class="shrink-0" layout="">
              <template #left>
                <span class="text-sm text-g-500 inline-flex items-center gap-1">
                  存疑 {{ doubts.length }} 条
                  <PageTipIcon
                    content="存疑归档上限：存疑人物数 ≤ 总人物数的 5%，每条须填写原因与考证备注。"
                  />
                </span>
              </template>
            </ArtTableHeader>
            <div class="review-pane__table">
              <ArtTable
                :loading="loading"
                :data="doubtPageRows"
                :columns="doubtColumns"
                :pagination="doubtPagination"
                :show-table-header="false"
                @pagination:size-change="onDoubtSizeChange"
                @pagination:current-change="onDoubtPageChange"
              />
            </div>
          </div>
        </ElTabPane>

        <ElTabPane label="审核结果" name="logs">
          <div class="review-pane">
            <ArtTableHeader class="shrink-0" layout="">
              <template #left>
                <span class="text-sm text-g-500"
                  >共 {{ resultRows.length }} 条（含人员状态与操作痕迹）</span
                >
              </template>
            </ArtTableHeader>
            <div class="review-pane__table">
              <ArtTable
                :loading="loading"
                :data="resultPageRows"
                :columns="resultColumns"
                :pagination="resultPagination"
                :show-table-header="false"
                empty-text="暂无审核结果"
                @pagination:size-change="onResultSizeChange"
                @pagination:current-change="onResultPageChange"
              />
            </div>
          </div>
        </ElTabPane>

        <ElTabPane name="conflicts">
          <template #label>
            <span class="inline-flex items-center gap-1">
              逻辑冲突
              <ElTag v-if="conflictList.openCount" size="small" type="warning" effect="plain">
                {{ conflictList.openCount }}
              </ElTag>
            </span>
          </template>
          <div class="review-pane">
            <ArtTableHeader class="shrink-0" layout="">
              <template #left>
                <span class="text-sm text-g-500 inline-flex items-center gap-1 flex-wrap">
                  <ArtSvgIcon icon="ri:flashlight-line" class="text-base text-warning" />
                  共 {{ conflictList.total }} 条 · 待处理 {{ conflictList.openCount }} · 已确认
                  {{ conflictList.ackedCount }} · 存疑 {{ conflictList.doubtCount }}
                  <PageTipIcon
                    content="产品 §1.4：MVP 基础版仅标黄提醒，不阻断终审放行。五维：年代冲突、断代缺失、重复人物、关系异常、字辈不匹配。"
                  />
                </span>
              </template>
              <template #right>
                <ElSelect
                  v-model="conflictDimension"
                  clearable
                  placeholder="全部维度"
                  class="!w-36"
                  size="small"
                >
                  <ElOption
                    v-for="opt in conflictDimensionOptions"
                    :key="opt.value"
                    :label="opt.label"
                    :value="opt.value"
                  />
                </ElSelect>
              </template>
            </ArtTableHeader>
            <div class="review-pane__table">
              <ArtTable
                :loading="conflictLoading"
                :data="conflictPageRows"
                :columns="conflictColumns"
                :pagination="conflictPagination"
                :show-table-header="false"
                row-key="key"
                empty-text="未检测到逻辑冲突"
                :row-class-name="conflictRowClassName"
                @pagination:size-change="onConflictSizeChange"
                @pagination:current-change="onConflictPageChange"
              />
            </div>
          </div>
        </ElTabPane>
      </ElTabs>
    </ElCard>

    <PersonDetailDialog
      v-model:visible="detailVisible"
      :person="detailPerson"
      :persons="persons"
      :relations="relations"
    >
      <template #footer>
        <ElButton @click="detailVisible = false">关闭</ElButton>
        <ElButton type="success" plain @click="decideFromDetail(1)">通过</ElButton>
        <ElButton type="warning" plain @click="doubtFromDetail">存疑</ElButton>
        <ElButton type="danger" plain @click="decideFromDetail(3)">驳回</ElButton>
      </template>
    </PersonDetailDialog>
  </div>
</template>

<script setup lang="ts">
  import { ElButton, ElMessage, ElMessageBox, ElOption, ElSelect, ElTag } from 'element-plus'
  import { useRoute } from 'vue-router'
  import { useGenealogyContext } from '@/hooks/core/useGenealogyContext'
  import { useGenealogyStore } from '@/store/modules/genealogy'
  import {
    fetchDoubtList,
    fetchFinalPass,
    fetchPendingReview,
    fetchResolveDoubt,
    fetchReviewPerson,
    fetchReviewState
  } from '@/api/workflow'
  import {
    fetchLogicConflicts,
    fetchUpdateLogicConflictStatus
  } from '@/api/logic-conflict'
  import { fetchPersonList } from '@/api/person'
  import { fetchRelationList } from '@/api/relationship'
  import { FATHER_REL_TYPES } from '@/mock/relationship'
  import { isAffinalPerson } from '@/utils/genealogy/person-lineage'
  import { LOGIC_CONFLICT_DIMENSION_LABEL } from '@/utils/genealogy/logic-conflict'
  import { displayXingdi } from '@/utils/genealogy/xingdi'
  import PersonDetailDialog from '@/views/genealogy/collect/modules/person-detail-dialog.vue'
  import StageFlowActions from '@/components/business/stage-flow-actions/index.vue'
  import type { ColumnOption } from '@/types'
  import type { ReviewState } from '@/mock/workflow'

  /** 审核结果：人员当前状态 + 最近操作痕迹（合并一行） */
  interface ResultRow {
    key: string
    nameWei: string
    generation: number | null
    kind: '本族' | '姻亲' | '系统'
    status: Api.Person.ReviewStatus | null
    action: string
    operator: string
    createdAt: string
    note: string
  }

  defineOptions({ name: 'GenealogyReview' })

  useGenealogyContext()

  const route = useRoute()
  const genealogyStore = useGenealogyStore()

  const genealogyId = computed(() => Number(route.params.id) || 0)
  const isSimple = computed(() => genealogyStore.currentMode === 'simple')
  const activeTab = ref('pending')
  const loading = ref(false)
  const refreshing = ref(false)
  const finalizing = ref(false)
  const pending = ref<Api.Review.PendingItem[]>([])
  const persons = ref<Api.Person.Item[]>([])
  const relations = ref<Api.Relationship.Item[]>([])
  const detailVisible = ref(false)
  const detailPerson = ref<Api.Person.Item | null>(null)
  const doubts = ref<Api.Review.DoubtItem[]>([])
  const reviewState = ref<ReviewState>({ finalPassed: false, logs: [] })
  const personTotal = ref(0)
  const resultRows = ref<ResultRow[]>([])
  const conflictLoading = ref(false)
  const conflictList = ref<Api.Review.LogicConflictList>({
    genealogyId: 0,
    total: 0,
    openCount: 0,
    ackedCount: 0,
    doubtCount: 0,
    blocksFinalPass: false,
    items: []
  })
  const conflictDimension = ref<Api.Review.LogicConflictDimension | ''>('')
  const conflictDimensionOptions = (
    Object.entries(LOGIC_CONFLICT_DIMENSION_LABEL) as [
      Api.Review.LogicConflictDimension,
      string
    ][]
  ).map(([value, label]) => ({ value, label }))

  const pendingPagination = reactive({ current: 1, size: 10, total: 0 })
  const doubtPagination = reactive({ current: 1, size: 10, total: 0 })
  const resultPagination = reactive({ current: 1, size: 10, total: 0 })
  const conflictPagination = reactive({ current: 1, size: 10, total: 0 })

  const slicePage = <T,>(list: T[], page: { current: number; size: number; total: number }) => {
    page.total = list.length
    const maxPage = Math.max(1, Math.ceil(list.length / page.size) || 1)
    if (page.current > maxPage) page.current = maxPage
    const start = (page.current - 1) * page.size
    return list.slice(start, start + page.size)
  }

  const filteredConflicts = computed(() => {
    const items = conflictList.value.items || []
    if (!conflictDimension.value) return items
    return items.filter((row) => row.dimension === conflictDimension.value)
  })

  const pendingPageRows = computed(() => slicePage(pending.value, pendingPagination))
  const doubtPageRows = computed(() => slicePage(doubts.value, doubtPagination))
  const resultPageRows = computed(() => slicePage(resultRows.value, resultPagination))
  const conflictPageRows = computed(() => slicePage(filteredConflicts.value, conflictPagination))

  const doubtRatioText = computed(() => {
    if (!personTotal.value) return '0/0'
    return `${doubts.value.length}/${personTotal.value}（${(
      (doubts.value.length / personTotal.value) *
      100
    ).toFixed(1)}%）`
  })

  const statusLabel = (s: Api.Person.ReviewStatus) => {
    if (s === 3) return '待整改'
    if (s === 2) return '存疑'
    if (s === 1) return '已通过'
    return '未审核'
  }

  const dash = (value?: string | null) => {
    const text = (value || '').trim()
    return text || '—'
  }

  const genderText = (gender: Api.Person.Gender) =>
    gender === 1 ? '男' : gender === 2 ? '女' : '未知'

  const nameOf = (id: number) => persons.value.find((p) => p.id === id)?.nameWei || '—'

  const fatherKindLabel: Record<string, string> = {
    father: '父',
    sifu: '嗣父',
    jiantiao: '兼祧父',
    jifu: '继父',
    yifu: '义父'
  }

  const spouseNames = (personId: number) => {
    const seen = new Set<number>()
    const names: string[] = []
    for (const rel of relations.value) {
      if (rel.relType !== 'spouse' && rel.relType !== 'zhuixu') continue
      const other =
        rel.fromPersonId === personId
          ? rel.toPersonId
          : rel.toPersonId === personId
            ? rel.fromPersonId
            : 0
      if (!other || seen.has(other)) continue
      seen.add(other)
      names.push(nameOf(other))
    }
    return names.length ? names.join('、') : '—'
  }

  /** 待审行要核对的活数据，而不是重复一遍审核状态 */
  const factLines = (person: Api.Person.Item) => {
    const head = `第${person.generation}世 · ${genderText(person.gender)} · 字 ${dash(person.nameZi)} · 号 ${dash(person.nameHao)}`
    const life = `生 ${dash(person.birthDate)} · 卒 ${dash(person.deathDate)} · 籍贯 ${dash(person.nativePlace)}`
    const lines = [head]
    if (isAffinalPerson(person, relations.value)) {
      lines.push(`婚配 ${spouseNames(person.id)}`)
    } else {
      const mine = relations.value.filter((rel) => rel.fromPersonId === person.id)
      const father = mine.find((rel) =>
        (FATHER_REL_TYPES as readonly string[]).includes(rel.relType)
      )
      const mother = mine.find((rel) => rel.relType === 'mother')
      const fatherText = father
        ? `${fatherKindLabel[father.relType] || '父'} ${nameOf(father.toPersonId)}`
        : '父 —'
      lines.push(
        `字辈 ${dash(person.zibei)} · 排行 ${displayXingdi(person, relations.value, persons.value)}`
      )
      lines.push(
        `${fatherText} · 生母 ${mother ? nameOf(mother.toPersonId) : '—'} · 婚配 ${spouseNames(person.id)}`
      )
    }
    lines.push(life)
    if (person.burialPlace?.trim()) lines.push(`墓葬 ${person.burialPlace.trim()}`)
    if (person.biography?.trim()) lines.push(person.biography.trim().slice(0, 48))
    return lines
  }

  const pendingColumns = computed<ColumnOption[]>(() => [
    {
      prop: 'title',
      label: '对象',
      minWidth: 120,
      formatter: (row: Api.Review.PendingItem) => row.title
    },
    {
      prop: 'facts',
      label: '核对内容',
      minWidth: 360,
      formatter: (row: Api.Review.PendingItem) => {
        const person =
          row.targetType === 'person'
            ? persons.value.find((item) => item.id === row.targetId)
            : undefined
        if (!person) {
          return h('span', { class: 'text-xs text-g-500' }, row.detail || '—')
        }
        return h(
          'div',
          { class: 'py-1 text-xs leading-5 text-g-700 whitespace-normal' },
          factLines(person).map((line) => h('div', line))
        )
      }
    },
    {
      prop: 'status',
      label: '状态',
      width: 100,
      formatter: (row: Api.Review.PendingItem) =>
        h(ElTag, { size: 'small', type: row.status === 3 ? 'danger' : 'warning' }, () =>
          statusLabel(row.status)
        )
    },
    {
      prop: 'operation',
      label: '操作',
      width: 280,
      fixed: 'right',
      formatter: (row: Api.Review.PendingItem) => {
        if (row.targetType !== 'person') {
          return h(ElTag, { size: 'small', type: 'info' }, () => '请在章节中补全文')
        }
        return h('div', { class: 'flex items-center gap-1 flex-wrap' }, [
          h(
            ElButton,
            { size: 'small', type: 'primary', plain: true, onClick: () => openDetail(row) },
            () => '核对'
          ),
          h(
            ElButton,
            { size: 'small', type: 'success', plain: true, onClick: () => review(row, 1) },
            () => '通过'
          ),
          h(
            ElButton,
            { size: 'small', type: 'warning', plain: true, onClick: () => markDoubt(row) },
            () => '存疑'
          ),
          h(
            ElButton,
            { size: 'small', type: 'danger', plain: true, onClick: () => review(row, 3) },
            () => '驳回'
          )
        ])
      }
    }
  ])

  const doubtColumns = computed<ColumnOption[]>(() => [
    {
      prop: 'nameWei',
      label: '成员',
      minWidth: 120,
      formatter: (row: Api.Review.DoubtItem) => row.nameWei
    },
    {
      prop: 'generation',
      label: '世代',
      width: 90,
      formatter: (row: Api.Review.DoubtItem) => `第${row.generation}世`
    },
    {
      prop: 'reason',
      label: '存疑原因',
      minWidth: 200,
      formatter: (row: Api.Review.DoubtItem) => row.reason || '—'
    },
    {
      prop: 'operation',
      label: '操作',
      width: 200,
      fixed: 'right',
      formatter: (row: Api.Review.DoubtItem) =>
        h('div', { class: 'flex items-center gap-1 flex-wrap' }, [
          h(
            ElButton,
            { size: 'small', type: 'success', plain: true, onClick: () => resolve(row, true) },
            () => '解除存疑'
          ),
          h(ElButton, { size: 'small', onClick: () => resolve(row, false) }, () => '补充备注')
        ])
    }
  ])

  const statusTagType = (s: Api.Person.ReviewStatus) => {
    if (s === 1) return 'success' as const
    if (s === 2) return 'warning' as const
    if (s === 3) return 'danger' as const
    return 'info' as const
  }

  const conflictStatusLabel = (s: Api.Review.LogicConflictStatus) => {
    if (s === 'acked') return '已确认'
    if (s === 'doubt') return '存疑'
    return '待处理'
  }

  const conflictStatusType = (s: Api.Review.LogicConflictStatus) => {
    if (s === 'acked') return 'success' as const
    if (s === 'doubt') return 'info' as const
    return 'warning' as const
  }

  const conflictRowClassName = ({ row }: { row: Api.Review.LogicConflictItem }) =>
    row.status === 'open' ? 'logic-conflict-row--warn' : ''

  const conflictColumns = computed<ColumnOption[]>(() => [
    {
      prop: 'dimension',
      label: '维度',
      width: 120,
      formatter: (row: Api.Review.LogicConflictItem) =>
        h(ElTag, { size: 'small', type: 'warning', effect: 'plain' }, () =>
          LOGIC_CONFLICT_DIMENSION_LABEL[row.dimension] || row.dimension
        )
    },
    {
      prop: 'title',
      label: '问题',
      minWidth: 140,
      formatter: (row: Api.Review.LogicConflictItem) => row.title
    },
    {
      prop: 'detail',
      label: '说明',
      minWidth: 280,
      formatter: (row: Api.Review.LogicConflictItem) =>
        h('span', { class: 'text-xs leading-5 whitespace-normal' }, row.detail || '—')
    },
    {
      prop: 'status',
      label: '状态',
      width: 100,
      formatter: (row: Api.Review.LogicConflictItem) =>
        h(ElTag, { size: 'small', type: conflictStatusType(row.status) }, () =>
          conflictStatusLabel(row.status)
        )
    },
    {
      prop: 'operation',
      label: '操作',
      width: 220,
      fixed: 'right',
      formatter: (row: Api.Review.LogicConflictItem) =>
        h('div', { class: 'flex items-center gap-1 flex-wrap' }, [
          h(
            ElButton,
            {
              size: 'small',
              type: 'success',
              plain: true,
              disabled: row.status === 'acked',
              onClick: () => setConflictStatus(row, 'acked')
            },
            () => '确认'
          ),
          h(
            ElButton,
            {
              size: 'small',
              type: 'warning',
              plain: true,
              disabled: row.status === 'doubt',
              onClick: () => setConflictStatus(row, 'doubt')
            },
            () => '存疑'
          ),
          h(
            ElButton,
            {
              size: 'small',
              disabled: row.status === 'open',
              onClick: () => setConflictStatus(row, 'open')
            },
            () => '重置'
          )
        ])
    }
  ])

  const resultColumns = computed<ColumnOption[]>(() => [
    {
      prop: 'nameWei',
      label: '对象',
      minWidth: 120,
      formatter: (row: ResultRow) => row.nameWei
    },
    {
      prop: 'generation',
      label: '世代',
      width: 90,
      formatter: (row: ResultRow) => (row.generation == null ? '—' : `第${row.generation}世`)
    },
    {
      prop: 'kind',
      label: '归属',
      width: 90,
      formatter: (row: ResultRow) =>
        h(
          ElTag,
          {
            size: 'small',
            type: row.kind === '本族' ? 'primary' : row.kind === '姻亲' ? 'info' : 'warning'
          },
          () => row.kind
        )
    },
    {
      prop: 'status',
      label: '审核状态',
      width: 100,
      formatter: (row: ResultRow) => {
        if (row.status == null) return h('span', { class: 'text-g-400' }, '—')
        return h(ElTag, { size: 'small', type: statusTagType(row.status) }, () =>
          statusLabel(row.status!)
        )
      }
    },
    {
      prop: 'action',
      label: '最近动作',
      width: 120,
      formatter: (row: ResultRow) => row.action || '—'
    },
    {
      prop: 'operator',
      label: '操作人',
      width: 168,
      className: 'whitespace-nowrap',
      formatter: (row: ResultRow) => row.operator || '—'
    },
    {
      prop: 'createdAt',
      label: '时间',
      width: 200,
      className: 'whitespace-nowrap',
      formatter: (row: ResultRow) => row.createdAt || '—'
    },
    {
      prop: 'note',
      label: '备注',
      minWidth: 140,
      formatter: (row: ResultRow) => row.note || '—'
    }
  ])

  const buildResultRows = (
    persons: Api.Person.Item[],
    relations: Api.Relationship.Item[],
    logs: Api.Review.LogItem[]
  ): ResultRow[] => {
    const nameSet = new Set(persons.map((p) => p.nameWei))
    const latestByName = new Map<string, Api.Review.LogItem>()
    for (const log of logs) {
      const target = (log.target || '').trim()
      if (!target || target === '全书' || !nameSet.has(target)) continue
      if (!latestByName.has(target)) latestByName.set(target, log)
    }

    const personRows: ResultRow[] = persons
      .slice()
      .sort((a, b) => a.generation - b.generation || a.id - b.id)
      .map((person) => {
        const log = latestByName.get(person.nameWei)
        return {
          key: `person-${person.id}`,
          nameWei: person.nameWei,
          generation: person.generation,
          kind: isAffinalPerson(person, relations) ? '姻亲' : '本族',
          status: person.reviewStatus ?? 0,
          action: log?.action || '',
          operator: log?.operator || '',
          createdAt: log?.createdAt || '',
          note: person.reviewNote || log?.remark || ''
        }
      })

    const systemRows: ResultRow[] = logs
      .filter((log) => {
        const target = (log.target || '').trim()
        return !target || target === '全书' || !nameSet.has(target)
      })
      .map((log) => ({
        key: `log-${log.id}`,
        nameWei: log.target || '系统',
        generation: null,
        kind: '系统' as const,
        status: null,
        action: log.action || '',
        operator: log.operator || '',
        createdAt: log.createdAt || '',
        note: log.remark || ''
      }))

    return [...systemRows, ...personRows]
  }

  const refreshList = async () => {
    refreshing.value = true
    try {
      await load()
    } finally {
      refreshing.value = false
    }
  }

  const loadConflicts = async () => {
    if (!genealogyId.value || isSimple.value) return
    conflictLoading.value = true
    try {
      conflictList.value = await fetchLogicConflicts(genealogyId.value)
      conflictPagination.total = filteredConflicts.value.length
    } catch (e: any) {
      ElMessage.error(e?.message || '逻辑冲突检测失败')
    } finally {
      conflictLoading.value = false
    }
  }

  const load = async () => {
    if (!genealogyId.value || isSimple.value) return
    loading.value = true
    try {
      const [p, d, s, personRes, relationList] = await Promise.all([
        fetchPendingReview(genealogyId.value),
        fetchDoubtList(genealogyId.value),
        fetchReviewState(genealogyId.value),
        fetchPersonList({
          genealogyId: genealogyId.value,
          current: 1,
          size: 500,
          scope: 'active',
          lineageScope: 'all'
        }),
        fetchRelationList(genealogyId.value)
      ])
      pending.value = p
      persons.value = personRes.records
      relations.value = relationList
      doubts.value = d
      reviewState.value = s
      personTotal.value = personRes.total
      resultRows.value = buildResultRows(personRes.records, relationList, s.logs || [])
      pendingPagination.total = p.length
      doubtPagination.total = d.length
      resultPagination.total = resultRows.value.length
      await loadConflicts()
    } catch (e: any) {
      ElMessage.error(e?.message || '加载失败')
    } finally {
      loading.value = false
    }
  }

  const setConflictStatus = async (
    row: Api.Review.LogicConflictItem,
    status: Api.Review.LogicConflictStatus
  ) => {
    try {
      const updated = await fetchUpdateLogicConflictStatus(genealogyId.value, row.key, status)
      const items = conflictList.value.items.map((item) =>
        item.key === updated.key ? { ...item, status: updated.status } : item
      )
      conflictList.value = {
        ...conflictList.value,
        ...summarizeLocal(items),
        items
      }
      ElMessage.success(
        status === 'acked' ? '已确认' : status === 'doubt' ? '已标记存疑' : '已重置为待处理'
      )
    } catch (e: any) {
      ElMessage.error(e?.message || '更新失败')
    }
  }

  const summarizeLocal = (items: Api.Review.LogicConflictItem[]) => {
    let openCount = 0
    let ackedCount = 0
    let doubtCount = 0
    for (const item of items) {
      if (item.status === 'acked') ackedCount++
      else if (item.status === 'doubt') doubtCount++
      else openCount++
    }
    return { total: items.length, openCount, ackedCount, doubtCount, blocksFinalPass: false }
  }

  const onTabChange = () => {
    // 切 Tab 时保持当前分页即可
  }

  const onPendingSizeChange = (size: number) => {
    pendingPagination.size = size
    pendingPagination.current = 1
  }
  const onPendingPageChange = (page: number) => {
    pendingPagination.current = page
  }
  const onDoubtSizeChange = (size: number) => {
    doubtPagination.size = size
    doubtPagination.current = 1
  }
  const onDoubtPageChange = (page: number) => {
    doubtPagination.current = page
  }
  const onResultSizeChange = (size: number) => {
    resultPagination.size = size
    resultPagination.current = 1
  }
  const onResultPageChange = (page: number) => {
    resultPagination.current = page
  }
  const onConflictSizeChange = (size: number) => {
    conflictPagination.size = size
    conflictPagination.current = 1
  }
  const onConflictPageChange = (page: number) => {
    conflictPagination.current = page
  }

  watch(conflictDimension, () => {
    conflictPagination.current = 1
  })

  const openDetail = (item: Api.Review.PendingItem) => {
    const person = persons.value.find((row) => row.id === item.targetId)
    if (!person) {
      ElMessage.warning('未找到该人物的当前资料')
      return
    }
    detailPerson.value = person
    detailVisible.value = true
  }

  const pendingItemOf = (personId: number) =>
    pending.value.find((item) => item.targetType === 'person' && item.targetId === personId)

  const decideFromDetail = async (status: Api.Person.ReviewStatus) => {
    const person = detailPerson.value
    if (!person) return
    const item = pendingItemOf(person.id)
    if (!item) return
    await review(item, status)
    if (!pending.value.some((row) => row.targetId === person.id)) detailVisible.value = false
  }

  const doubtFromDetail = async () => {
    const person = detailPerson.value
    if (!person) return
    const item = pendingItemOf(person.id)
    if (!item) return
    await markDoubt(item)
    if (!pending.value.some((row) => row.targetId === person.id)) detailVisible.value = false
  }

  const review = async (item: Api.Review.PendingItem, status: Api.Person.ReviewStatus) => {
    try {
      let note = ''
      if (status === 3) {
        const { value } = await ElMessageBox.prompt('请填写驳回整改说明', '驳回', {
          inputPattern: /.+/,
          inputErrorMessage: '请填写说明'
        })
        note = value
      }
      await fetchReviewPerson(genealogyId.value, item.targetId, status, note)
      ElMessage.success('已更新')
      await load()
    } catch (e: any) {
      if (e === 'cancel' || e === 'close') return
      ElMessage.error(e?.message || '操作失败')
    }
  }

  const markDoubt = async (item: Api.Review.PendingItem) => {
    try {
      const { value } = await ElMessageBox.prompt('请填写存疑原因与考证备注', '标记存疑', {
        inputPattern: /.+/,
        inputErrorMessage: '存疑必须填写原因'
      })
      await fetchReviewPerson(genealogyId.value, item.targetId, 2, value)
      ElMessage.success('已标记存疑')
      await load()
    } catch (e: any) {
      if (e === 'cancel' || e === 'close') return
      ElMessage.error(e?.message || '操作失败')
    }
  }

  const resolve = async (item: Api.Review.DoubtItem, pass: boolean) => {
    try {
      const { value } = await ElMessageBox.prompt(
        pass ? '确认解除存疑说明' : '补充考证备注',
        pass ? '解除存疑' : '补充备注',
        {
          inputValue: item.note || item.reason,
          inputPattern: /.+/,
          inputErrorMessage: '请填写备注'
        }
      )
      await fetchResolveDoubt(genealogyId.value, item.id, pass, value)
      ElMessage.success(pass ? '已解除存疑' : '已更新备注')
      load()
    } catch (e: any) {
      if (e === 'cancel' || e === 'close') return
      ElMessage.error(e?.message || '操作失败')
    }
  }

  const onFinalPass = async () => {
    // MVP 基础版：终审仅校验待审/存疑比例，不依赖逻辑冲突清零（产品 §1.4）
    finalizing.value = true
    try {
      await fetchFinalPass(genealogyId.value)
      ElMessage.success('终审放行成功，可推进至智能排版')
      load()
    } catch (e: any) {
      ElMessage.error(e?.message || '终审失败')
    } finally {
      finalizing.value = false
    }
  }

  watch(
    () => [genealogyId.value, isSimple.value] as const,
    () => {
      pendingPagination.current = 1
      doubtPagination.current = 1
      resultPagination.current = 1
      conflictPagination.current = 1
      conflictDimension.value = ''
      load()
    },
    { immediate: true }
  )
</script>

<style scoped lang="scss">
  .review-main {
    flex: 1;
    min-height: 0;
    display: flex;
    flex-direction: column;

    :deep(.el-card__body) {
      display: flex;
      flex-direction: column;
      height: 100%;
      min-height: 0;
      overflow: hidden;
      padding-top: 8px;
      padding-bottom: 12px;
    }
  }

  .review-tabs {
    display: flex;
    flex: 1;
    flex-direction: column;
    min-height: 0;
    height: 100%;

    :deep(.el-tabs__header) {
      flex-shrink: 0;
      margin-bottom: 12px;
    }

    :deep(.el-tabs__content) {
      flex: 1;
      min-height: 0;
      overflow: hidden;
    }

    :deep(.el-tab-pane) {
      height: 100%;
    }
  }

  /* Tabs + 顶栏会压缩可用高度；用 flex 吃满剩余空间，避免 ArtTable 高度 calc 把分页裁切 */
  .review-pane {
    display: flex;
    flex-direction: column;
    height: 100%;
    min-height: 0;
  }

  .review-pane__table {
    flex: 1;
    min-height: 0;
    overflow: hidden;

    :deep(.art-table) {
      height: 100% !important;
      display: flex;
      flex-direction: column;
      overflow: hidden;

      .el-table {
        flex: 1;
        min-height: 0;
        margin-top: 0;
      }

      .pagination {
        flex-shrink: 0;
        margin-top: 8px;
      }

      /* 待处理冲突标黄 · 产品 §1.4 基础版 */
      .logic-conflict-row--warn > td {
        background-color: rgba(245, 158, 11, 0.12) !important;
      }
    }
  }
</style>
