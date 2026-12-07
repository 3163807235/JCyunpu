<!-- 人员列表 · 沿用脚手架用户管理 ArtTable/useTable，列名对齐族谱字段 · v3.1.6 §3.4 -->
<template>
  <div class="person-list-page art-full-height">
    <ElAlert
      v-if="memberReadOnly"
      class="mb-3! shrink-0"
      type="info"
      :closable="false"
      :title="
        selfPersonId
          ? '这里只显示父母、自己和兄弟姊妹，以及自己与兄弟姊妹的子女（上下各一辈）。只能编辑自己这一条，世代和亲属关系由委员会维护。'
          : '尚未认领自己的人物。请到个人中心申请认领，通过后才能看到家人并编辑自己的资料。'
      "
    />
    <ElAlert
      v-else-if="subscriptionExpired"
      class="mb-3! shrink-0"
      type="error"
      :closable="false"
      title="订阅已过期：仅可浏览，不可新增、编辑、导入或删除。请续费后恢复。"
    />
    <ElAlert
      v-else-if="quotaExhausted"
      class="mb-3! shrink-0"
      type="warning"
      :closable="false"
      title="人物额度已用尽：已禁用新增与导入，仍可编辑已有人物。请扩容或清理回收站。"
    />

    <PersonSearch v-model="searchForm" @search="handleSearch" @reset="handleReset" />

    <p v-if="!memberReadOnly" class="text-xs text-g-500 mb-3 shrink-0">
      额度
      {{ personUsed }}
      /
      {{
        personLimit
      }}（含回收站占用）。默认仅显示本族主系；姻亲配偶请用筛选「仅姻亲配偶」或「全部人物」。
    </p>

    <ElCard class="art-table-card" shadow="never">
      <ArtTableHeader v-model:columns="columnChecks" :loading="loading" @refresh="refreshAll">
        <template #left>
          <ElSpace wrap>
            <ElButton v-if="!memberReadOnly" @click="reviewVisible = true">认领与资料确认</ElButton>
            <ElButton v-if="!memberReadOnly" @click="trashVisible = true">回收站</ElButton>
            <ElButton :disabled="!canWrite || quotaExhausted" @click="importVisible = true">
              批量导入
            </ElButton>
            <ElButton
              v-if="showCreateFirst"
              type="primary"
              :disabled="!canWrite || quotaExhausted"
              v-ripple
              @click="openCreate"
            >
              新增人物
            </ElButton>
          </ElSpace>
        </template>
      </ArtTableHeader>

      <ArtTable
        :loading="loading"
        :data="data"
        :columns="columns"
        :pagination="pagination"
        :empty-text="listEmptyText"
        @pagination:size-change="handleSizeChange"
        @pagination:current-change="handleCurrentChange"
      />
    </ElCard>

    <PersonFormDialog
      v-model:visible="formVisible"
      :genealogy-id="genealogyId"
      :edit-item="editItem"
      :relate-from="relateFrom"
      :lock-pre-held="editLockHeld"
      :lock-hint="editLockHint"
      @success="onPersonChanged"
    />
    <PersonTrashDrawer
      v-model:visible="trashVisible"
      :genealogy-id="genealogyId"
      @changed="onPersonChanged"
    />
    <PersonDetailDialog
      v-model:visible="detailVisible"
      :person="actionPerson"
      :persons="allPersons"
      :relations="relations"
    />
    <PersonFatherDialog
      v-model:visible="fatherVisible"
      :genealogy-id="genealogyId"
      :person="actionPerson"
      :persons="allPersons"
      :father-relations="actionFatherRels"
      :relations="relations"
      @success="onPersonChanged"
    />
    <PersonBatchChildrenDialog
      v-model:visible="batchChildrenVisible"
      :genealogy-id="genealogyId"
      :parent="actionPerson"
      @success="onPersonChanged"
    />
    <PersonImportDialog
      v-model:visible="importVisible"
      :genealogy-id="genealogyId"
      :person-limit="personLimit"
      @success="onPersonChanged"
    />
    <SelfProfileEditDialog
      v-model:visible="selfEditVisible"
      :genealogy-id="genealogyId"
      @saved="onPersonChanged"
    />
    <SelfProfileReviewDialog
      v-model:visible="reviewVisible"
      :genealogy-id="genealogyId"
      @changed="onPersonChanged"
    />
  </div>
</template>

<script setup lang="ts">
  import { ElMessage, ElMessageBox, ElTag, ElTooltip } from 'element-plus'
  import { useTable } from '@/hooks/core/useTable'
  import ArtSvgIcon from '@/components/core/base/art-svg-icon/index.vue'
  import ArtButtonMore, {
    type ButtonMoreItem
  } from '@/components/core/forms/art-button-more/index.vue'
  import { fetchPersonList, fetchSoftDeletePerson } from '@/api/person'
  import { fetchSelfProfile } from '@/api/self-profile'
  import { fetchSubscriptionSummary } from '@/api/genealogy'
  import { fetchRelationList } from '@/api/relationship'
  import { useEditLock } from '@/hooks/core/useEditLock'
  import { useGenealogyStore } from '@/store/modules/genealogy'
  import PersonFormDialog from './person-form-dialog.vue'
  import PersonTrashDrawer from './person-trash-drawer.vue'
  import PersonDetailDialog from './person-detail-dialog.vue'
  import PersonFatherDialog from './person-father-dialog.vue'
  import PersonBatchChildrenDialog from './person-batch-children-dialog.vue'
  // 异步加载：避免进人员列表就拉 xlsx / xlsx-js-style（后者会触发 Vite stream 警告）
  const PersonImportDialog = defineAsyncComponent(
    () => import('./person-import-dialog.vue')
  )
  import PersonSearch, { type PersonSearchParams } from './person-search.vue'
  import SelfProfileEditDialog from '../../settings/modules/self-profile-edit-dialog.vue'
  import SelfProfileReviewDialog from '../../settings/modules/self-profile-review-dialog.vue'
  import { displayXingdi } from '@/utils/genealogy/xingdi'
  import { filterPersonsByLineageScope, isAffinalPerson } from '@/utils/genealogy/person-lineage'
  import { canSoftDeletePerson, getPersonDeleteBlockReason } from '@/utils/genealogy/person-delete'

  defineOptions({ name: 'PersonListTab' })

  const props = defineProps<{ genealogyId: number }>()

  const genealogyStore = useGenealogyStore()
  const allPersons = ref<Api.Person.Item[]>([])
  const relations = ref<Api.Relationship.Item[]>([])
  const formVisible = ref(false)
  const trashVisible = ref(false)
  const detailVisible = ref(false)
  const fatherVisible = ref(false)
  const batchChildrenVisible = ref(false)
  const importVisible = ref(false)
  const selfEditVisible = ref(false)
  const reviewVisible = ref(false)
  const selfPersonId = ref<number | null>(null)
  const editItem = ref<Api.Person.Item | null>(null)
  const relateFrom = ref<Api.Person.Item | null>(null)
  const actionPerson = ref<Api.Person.Item | null>(null)
  /** 编辑锁已在打开弹窗前抢到（§1.6，防闪屏） */
  const editLockHeld = ref(false)
  const editLockHint = ref('')
  const editLockBusy = ref(false)
  const { acquire: acquireEditLock, release: releaseEditLock } = useEditLock()
  /** 已拉取过全量名单，避免加载前误显「新增人物」 */
  const personsBootstrapped = ref(false)

  const personUsed = ref(0)
  const personLimit = ref(50)
  const subscriptionStatus = ref<Api.Subscription.Status>('trial')

  const searchForm = ref<PersonSearchParams>({
    keyword: undefined,
    generation: undefined,
    gender: undefined,
    isAlive: undefined,
    lineageScope: 'lineage'
  })

  const quotaExhausted = computed(() => personUsed.value >= personLimit.value)
  const subscriptionExpired = computed(() => subscriptionStatus.value === 'expired')
  /** 成员专题 M-P0：membership=member 强制只读 */
  const memberReadOnly = computed(() => genealogyStore.isMemberReadOnly)
  const canWrite = computed(() => !subscriptionExpired.value && !memberReadOnly.value)
  const canEdit = computed(() => !subscriptionExpired.value && !memberReadOnly.value)

  const assertCanWrite = (action = '操作') => {
    if (memberReadOnly.value) {
      ElMessage.warning(`族谱成员为只读，无法${action}`)
      return false
    }
    if (subscriptionExpired.value) {
      ElMessage.warning('订阅已过期，仅可浏览')
      return false
    }
    return true
  }

  const personNameMap = computed(() => {
    const map = new Map<number, string>()
    allPersons.value.forEach((p) => map.set(p.id, p.nameWei))
    return map
  })

  const fatherNameOf = (personId: number) => {
    const mine = relations.value.filter((r) => r.fromPersonId === personId)
    const bio = mine.find((r) => r.relType === 'father')
    if (bio) return personNameMap.value.get(bio.toPersonId) || '—'
    const other = mine.find((r) => ['sifu', 'jiantiao', 'jifu', 'yifu'].includes(r.relType))
    if (!other) return '—'
    const label =
      other.relType === 'sifu'
        ? '嗣'
        : other.relType === 'jiantiao'
          ? '兼祧'
          : other.relType === 'jifu'
            ? '继'
            : '义'
    return `${personNameMap.value.get(other.toPersonId) || '—'}（${label}）`
  }

  const chuChengOf = (personId: number) => {
    const mine = relations.value.filter((r) => r.fromPersonId === personId)
    const parts: string[] = []
    for (const r of mine) {
      const target = personNameMap.value.get(r.toPersonId) || `#${r.toPersonId}`
      if (r.relType === 'chuji') parts.push(`出继${target}`)
      else if (r.relType === 'sifu') parts.push(`承嗣${target}`)
      else if (r.relType === 'jiantiao') parts.push(`兼祧${target}`)
    }
    return parts.length ? parts.join('；') : '—'
  }

  const actionFatherRels = computed(() => {
    if (!actionPerson.value) return []
    return relations.value.filter(
      (r) => r.fromPersonId === actionPerson.value!.id && r.relType === 'father'
    )
  })

  const genderText = (g: Api.Person.Gender) => (g === 1 ? '男' : g === 2 ? '女' : '未知')
  const isAffinalRow = (row: Api.Person.Item) => isAffinalPerson(row, relations.value)

  /**
   * 操作列：文档约定 Remix Icon，经 ArtSvgIcon 使用（形如 ri:xxx）
   * 依据：项目原始文档 · 图标
   */
  const opIconBtn = (opts: {
    title: string
    /** Remix Icon，如 ri:pencil-line */
    icon: `ri:${string}`
    toneClass: string
    disabled?: boolean
    onClick: () => void
  }) =>
    h(
      ElTooltip,
      { content: opts.title, placement: 'top' },
      {
        default: () =>
          h(
            'button',
            {
              type: 'button',
              class: [
                'inline-flex items-center justify-center size-8 mr-2 rounded-md align-middle',
                opts.disabled
                  ? 'bg-g-200/50 text-g-400 cursor-not-allowed opacity-60'
                  : `c-p ${opts.toneClass}`
              ],
              disabled: opts.disabled,
              onClick: (e: Event) => {
                e.stopPropagation()
                if (opts.disabled) return
                opts.onClick()
              }
            },
            [h(ArtSvgIcon, { icon: opts.icon, class: 'text-base' })]
          )
      }
    )

  /** 三点更多：批量添加子女、删除（沿用 ArtButtonMore，与角色管理操作列一致） */
  const opMoreMenu = (row: Api.Person.Item) => {
    const deleteBlocked = !canSoftDeletePerson(row.id, relations.value)
    const deleteReason = getPersonDeleteBlockReason(row.id, relations.value)
    return h(ArtButtonMore, {
      list: [
        {
          key: 'batch',
          label: '批量添加子女',
          icon: 'ri:group-line',
          disabled: !canWrite.value || quotaExhausted.value
        },
        {
          key: 'delete',
          label: deleteBlocked ? '删除（有关联）' : '删除',
          icon: 'ri:delete-bin-5-line',
          color: 'var(--el-color-danger)',
          disabled: !canWrite.value || deleteBlocked
        }
      ],
      onClick: (item: ButtonMoreItem) => {
        if (item.disabled) {
          if (item.key === 'delete' && deleteReason) ElMessage.warning(deleteReason)
          return
        }
        if (item.key === 'batch') openBatchAddChildren(row)
        else if (item.key === 'delete') onDelete(row)
      }
    })
  }

  const fetchList = (
    params: Record<string, any>
  ): Promise<Api.Common.PaginatedResponse<Api.Person.Item>> =>
    fetchPersonList({
      genealogyId: props.genealogyId,
      current: params.current,
      size: params.size,
      keyword: params.keyword,
      generation: params.generation,
      gender: params.gender,
      isAlive: params.isAlive,
      lineageScope: memberReadOnly.value
        ? 'all'
        : (params.lineageScope as Api.Person.LineageScope) || 'lineage',
      scope: 'active'
    })

  const {
    columns,
    columnChecks,
    data,
    loading,
    pagination,
    getData,
    searchParams,
    resetSearchParams,
    handleSizeChange,
    handleCurrentChange,
    refreshData
  } = useTable({
    core: {
      apiFn: fetchList,
      apiParams: {
        current: 1,
        size: 10,
        genealogyId: props.genealogyId,
        scope: 'active',
        lineageScope: 'lineage'
      },
      immediate: false,
      columnsFactory: () => [
        {
          prop: 'personNo',
          label: '编号',
          width: 110,
          showOverflowTooltip: true
        },
        {
          prop: 'nameWei',
          label: '成员（姓名）',
          minWidth: 160,
          formatter: (row) => {
            const affinal = isAffinalRow(row)
            const tip = [
              row.nameWei,
              row.nameZi ? `字${row.nameZi}` : '',
              affinal ? '姻亲' : '本族'
            ]
              .filter(Boolean)
              .join(' · ')
            const zi = row.nameZi
              ? h('span', { class: 'text-g-500 text-xs ml-1 shrink-0' }, `字${row.nameZi}`)
              : null
            const tag = h(
              ElTag,
              {
                size: 'small',
                type: affinal ? 'warning' : 'success',
                effect: 'plain',
                class: 'ml-1 shrink-0 align-middle'
              },
              () => (affinal ? '姻亲' : '本族')
            )
            // 单行省略 + 悬停气泡；勿 flex-wrap，否则行高被撑开
            return h(
              ElTooltip,
              { content: tip, placement: 'top', showAfter: 300 },
              {
                default: () =>
                  h('span', { class: 'inline-flex items-center max-w-full' }, [
                    h('span', { class: 'font-medium truncate' }, row.nameWei),
                    zi,
                    tag
                  ])
              }
            )
          }
        },
        {
          prop: 'gender',
          label: '性别',
          width: 70,
          formatter: (row) => genderText(row.gender)
        },
        {
          prop: 'generation',
          label: '世代',
          width: 80,
          formatter: (row) => `第${row.generation}世`
        },
        {
          prop: 'zibei',
          label: '字辈',
          width: 90,
          formatter: (row) => {
            const text = row.zibei || '—'
            const tip = row.zibeiDoubt ? `${text}（存疑）` : text
            return h(
              ElTooltip,
              { content: tip, placement: 'top', showAfter: 300, disabled: text === '—' },
              {
                default: () =>
                  h('span', { class: 'inline-flex items-center max-w-full' }, [
                    h('span', { class: 'truncate' }, text),
                    row.zibeiDoubt
                      ? h(
                          ElTag,
                          { size: 'small', type: 'warning', class: 'ml-1 shrink-0' },
                          () => '存疑'
                        )
                      : null
                  ])
              }
            )
          }
        },
        {
          prop: 'xingdi',
          label: '排行',
          width: 90,
          showOverflowTooltip: true,
          formatter: (row) => displayXingdi(row, relations.value, allPersons.value)
        },
        {
          prop: 'father',
          label: '父亲',
          minWidth: 100,
          showOverflowTooltip: true,
          formatter: (row) => fatherNameOf(row.id)
        },
        {
          prop: 'birthDate',
          label: '生',
          minWidth: 120,
          showOverflowTooltip: true,
          formatter: (row) => row.birthDate || '—'
        },
        {
          prop: 'deathDate',
          label: '卒',
          minWidth: 110,
          showOverflowTooltip: true,
          formatter: (row) => (row.isAlive === 1 ? '—' : row.deathDate || '—')
        },
        {
          prop: 'chuCheng',
          label: '出承',
          minWidth: 110,
          showOverflowTooltip: true,
          formatter: (row) => chuChengOf(row.id)
        },
        {
          prop: 'isAlive',
          label: '在世',
          width: 80,
          formatter: (row) => {
            if (row.isYoushang) {
              return h(ElTag, { size: 'small', type: 'warning', effect: 'plain' }, () => '幼殇')
            }
            return row.isAlive === 1 ? '在世' : '已故'
          }
        },
        {
          prop: 'contactPhone',
          label: '联系方式',
          minWidth: 130,
          showOverflowTooltip: true,
          formatter: (row) => row.contactPhone || '—'
        },
        {
          prop: 'boundNickname',
          label: '认领昵称',
          minWidth: 110,
          showOverflowTooltip: true,
          visible: false,
          checked: false,
          formatter: (row) => row.boundNickname || '—'
        },
        {
          prop: 'boundUserId',
          label: '认领账号ID',
          width: 120,
          visible: false,
          checked: false,
          formatter: (row) => (row.boundUserId ? String(row.boundUserId) : '—')
        },
        {
          prop: 'operation',
          label: '操作',
          width: 240,
          fixed: 'right',
          formatter: (row) => {
            const affinal = isAffinalRow(row)
            return h('div', { class: 'flex items-center flex-nowrap' }, [
              memberReadOnly.value
                ? null
                : opIconBtn({
                    title: affinal ? '姻亲请在主系人物下添加子女' : '添加子女',
                    icon: 'ri:user-add-line',
                    toneClass: 'bg-theme/12 text-theme',
                    disabled: affinal || !canWrite.value || quotaExhausted.value,
                    onClick: () => openAddChild(row)
                  }),
              opIconBtn({
                title: '查看详情',
                icon: 'ri:eye-line',
                toneClass: 'bg-info/12 text-info',
                onClick: () => openDetail(row)
              }),
              opIconBtn({
                title: memberReadOnly.value
                  ? row.id === selfPersonId.value
                    ? '编辑我的资料'
                    : '只能编辑自己的资料'
                  : '编辑',
                icon: 'ri:pencil-line',
                toneClass: 'bg-secondary/12 text-secondary',
                disabled: memberReadOnly.value
                  ? row.id !== selfPersonId.value || subscriptionExpired.value
                  : !canEdit.value,
                onClick: () => openEdit(row)
              }),
              memberReadOnly.value
                ? null
                : opIconBtn({
                    title: affinal ? '姻亲父系由主系维护' : '更改父节点 / 顶端可向上添加父亲',
                    icon: 'ri:git-branch-line',
                    toneClass: 'bg-theme/12 text-theme',
                    disabled: affinal || !canWrite.value,
                    onClick: () => openChangeFather(row)
                  }),
              memberReadOnly.value || affinal ? null : opMoreMenu(row)
            ])
          }
        }
      ]
    }
  })

  /**
   * 尚无本族主系时显示「新增人物」（首人入口）。
   * 须按 lineage 判定：删光主系后若只剩姻亲配偶，列表默认筛选为空，
   * 若仍用 allPersons.length 会误藏按钮，导致无法再建首人。
   * 有主系后一律走行内「添加子女」。
   */
  const lineagePersonCount = computed(
    () => filterPersonsByLineageScope(allPersons.value, relations.value, 'lineage').length
  )
  const showCreateFirst = computed(
    () => personsBootstrapped.value && lineagePersonCount.value === 0
  )
  const listEmptyText = computed(() => {
    if (memberReadOnly.value && !selfPersonId.value) return '尚未认领，请到个人中心申请'
    if (!personsBootstrapped.value) return '暂无数据'
    if (lineagePersonCount.value === 0) {
      if (quotaExhausted.value) {
        return '本族主系已空，但人物额度被回收站占用已用尽。请先到回收站彻底删除释放额度，再新增第一人。'
      }
      const affinalLeft = allPersons.value.length > 0
      return affinalLeft
        ? '本族主系已空（仍有姻亲配偶可在筛选「仅姻亲配偶」中查看）。请点击上方「新增人物」重建首人。'
        : '暂无人物，请点击上方「新增人物」录入第一人'
    }
    return '暂无匹配结果，可调整筛选条件'
  })

  const loadQuota = async () => {
    const summary = await fetchSubscriptionSummary()
    personUsed.value = summary.personUsed
    personLimit.value = summary.personLimit
    subscriptionStatus.value = summary.status
  }

  const loadRelations = async () => {
    const [rels, personRes] = await Promise.all([
      fetchRelationList(props.genealogyId),
      // 全量人物（含姻亲），供父亲列/表单候选；列表表格另走 lineageScope 筛选
      fetchPersonList({
        genealogyId: props.genealogyId,
        current: 1,
        size: 500,
        scope: 'active',
        lineageScope: 'all'
      })
    ])
    relations.value = rels
    allPersons.value = personRes.records
    personsBootstrapped.value = true
  }

  const loadSelf = async () => {
    if (!memberReadOnly.value) {
      selfPersonId.value = null
      return
    }
    const profile = await fetchSelfProfile(props.genealogyId)
    selfPersonId.value = profile.bound && profile.person ? profile.person.id : null
  }

  const refreshAll = async () => {
    await Promise.all([refreshData(), loadRelations(), loadQuota(), loadSelf()])
  }

  const handleSearch = (params: PersonSearchParams) => {
    const lineageScope = params.lineageScope || searchForm.value.lineageScope || 'lineage'
    // 与表单同步，避免仅改下拉未点搜索时 searchForm / searchParams 不一致
    searchForm.value = {
      ...searchForm.value,
      ...params,
      lineageScope
    }
    Object.assign(searchParams, {
      keyword: params.keyword,
      generation: params.generation,
      gender: params.gender,
      isAlive: params.isAlive,
      lineageScope,
      genealogyId: props.genealogyId,
      scope: 'active'
    })
    getData()
  }

  const handleReset = () => {
    searchForm.value = {
      keyword: undefined,
      generation: undefined,
      gender: undefined,
      isAlive: undefined,
      lineageScope: 'lineage'
    }
    resetSearchParams()
    Object.assign(searchParams, {
      genealogyId: props.genealogyId,
      scope: 'active',
      lineageScope: 'lineage'
    })
    getData()
  }

  const onPersonChanged = async () => {
    await loadQuota()
    await Promise.all([refreshData(), loadRelations()])
  }

  const clearEditLockState = async () => {
    await releaseEditLock()
    editLockHeld.value = false
    editLockHint.value = ''
  }

  const openCreate = () => {
    if (!assertCanWrite('新增')) return
    editItem.value = null
    relateFrom.value = null
    editLockHeld.value = false
    editLockHint.value = ''
    formVisible.value = true
  }

  /**
   * 编辑：先抢协作锁再开弹窗（产品 §1.6）
   * 冲突用居中 MessageBox，避免「先闪窗再关掉」
   */
  const openEdit = async (row: Api.Person.Item) => {
    if (memberReadOnly.value) {
      if (subscriptionExpired.value) {
        ElMessage.warning('订阅已过期，仅可浏览')
        return
      }
      if (row.id !== selfPersonId.value) {
        ElMessage.warning('只能编辑自己的资料')
        return
      }
      selfEditVisible.value = true
      return
    }
    if (!assertCanWrite('编辑')) return
    if (editLockBusy.value) return
    editLockBusy.value = true
    try {
      const allowForce = genealogyStore.current?.membership === 'owner'
      const holder = await acquireEditLock(
        {
          genealogyId: props.genealogyId,
          resourceType: 'person',
          resourceId: String(row.id)
        },
        { allowForce }
      )
      editLockHeld.value = true
      editLockHint.value = holder?.userName
        ? `编辑锁：${holder.userName}（你）持有`
        : '编辑锁：你正在编辑（约 30 秒心跳续租）'
      editItem.value = row
      relateFrom.value = null
      formVisible.value = true
    } catch (e: any) {
      await clearEditLockState()
      if (e?.code === 'LOCK_FORCE_CANCEL' || e?.message === 'cancel') return
      try {
        await ElMessageBox.alert(e?.message || '该人物正在被他人编辑，请稍后再试', '无法编辑', {
          type: 'warning',
          center: true,
          customClass: 'art-message-box',
          confirmButtonText: '知道了'
        })
      } catch {
        /* 关闭提示框 */
      }
    } finally {
      editLockBusy.value = false
    }
  }

  const openDetail = (row: Api.Person.Item) => {
    actionPerson.value = row
    detailVisible.value = true
  }

  /** 行内添加子女：与「新增人物」同一表单，固定为当前人的子女 */
  const openAddChild = (row: Api.Person.Item) => {
    if (!assertCanWrite('添加子女')) return
    editItem.value = null
    relateFrom.value = row
    editLockHeld.value = false
    editLockHint.value = ''
    formVisible.value = true
  }

  /** 批量添加子女 */
  const openBatchAddChildren = (row: Api.Person.Item) => {
    if (!assertCanWrite('批量添加子女')) return
    actionPerson.value = row
    batchChildrenVisible.value = true
  }

  const openChangeFather = (row: Api.Person.Item) => {
    if (!assertCanWrite('更改父节点')) return
    actionPerson.value = row
    fatherVisible.value = true
  }

  const onDelete = async (row: Api.Person.Item) => {
    if (!assertCanWrite('删除')) return
    const blockReason = getPersonDeleteBlockReason(row.id, relations.value)
    if (blockReason) {
      ElMessage.warning(blockReason)
      return
    }
    try {
      await ElMessageBox.confirm(`将「${row.nameWei}」移入回收站？额度暂不释放。`, '删除人物', {
        type: 'warning'
      })
      await fetchSoftDeletePerson(row.id)
      ElMessage.success('已移入回收站')
      await onPersonChanged()
    } catch (e: any) {
      if (e === 'cancel' || e === 'close') return
      ElMessage.error(e?.message || '删除失败')
    }
  }

  watch(formVisible, async (open) => {
    if (!open && editLockHeld.value) {
      await clearEditLockState()
    }
  })

  watch(
    () => props.genealogyId,
    async (id) => {
      if (!id) return
      personsBootstrapped.value = false
      // 刷新 membership，避免 session 缺字段导致编辑钮未禁用
      try {
        await genealogyStore.refreshFromServer(id)
      } catch {
        // 详情失败不阻断列表
      }
      await loadSelf()
      Object.assign(searchParams, {
        genealogyId: id,
        scope: 'active',
        lineageScope: memberReadOnly.value ? 'all' : searchForm.value.lineageScope || 'lineage'
      })
      await loadQuota()
      await Promise.all([getData(), loadRelations()])
    },
    { immediate: true }
  )
</script>
