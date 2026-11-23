<!-- 谱书章节 Tab · 分页对齐人员列表；弹窗左右分栏首叶预览 -->
<template>
  <div class="compose-pane">
    <ArtTableHeader class="shrink-0" layout="refresh" :loading="loading" @refresh="load">
      <template #left>
        <ElSpace wrap>
          <span class="text-sm text-g-500"
            >按需添加封面、谱序、世系图等全部章节类型；顺序即成册篇目顺序</span
          >
          <ElButton type="primary" v-ripple @click="openCreate">新增章节</ElButton>
        </ElSpace>
      </template>
    </ArtTableHeader>
    <div class="compose-pane__table">
      <ArtTable
        :loading="loading"
        :data="pageRows"
        :columns="columns"
        :pagination="pagination"
        :show-table-header="false"
        @pagination:size-change="onSizeChange"
        @pagination:current-change="onPageChange"
      />
    </div>

    <ElDialog
      v-model="dialogVisible"
      :title="editId ? '编辑章节' : '新增章节'"
      width="1080px"
      align-center
      destroy-on-close
      class="chapter-edit-dialog"
      @opened="onDialogOpened"
    >
      <div class="chapter-dialog-layout">
        <aside class="chapter-dialog-preview">
          <div class="chapter-dialog-preview__head">
            <span>成册预览</span>
            <span class="chapter-dialog-preview__hint">仅示首叶</span>
          </div>
          <div
            ref="previewStageRef"
            v-loading="previewLoading"
            class="chapter-dialog-preview__stage"
          >
            <div
              v-if="previewPlan"
              class="chapter-preview-fit"
              :style="{ width: `${previewFitW}px`, height: `${previewFitH}px` }"
            >
              <div
                class="chapter-preview-scaler"
                :style="{
                  width: `${VOLUME_PAGE_W}px`,
                  height: `${VOLUME_PAGE_H}px`,
                  transform: `scale(${previewScale})`
                }"
              >
                <FamilyTreeVolume
                  :key="previewKey"
                  class="chapter-preview-book"
                  :plan="previewPlan"
                />
              </div>
            </div>
            <ElEmpty v-else-if="!previewLoading" class="py-10" :description="previewEmptyText" />
          </div>
        </aside>

        <div class="chapter-dialog-form">
          <ElForm label-position="top">
            <ElFormItem label="类型">
              <ElSelect v-model="form.chapterType" class="w-full" @change="onTypeChange">
                <ElOption
                  v-for="(label, key) in typeLabels"
                  :key="key"
                  :label="label"
                  :value="key"
                />
              </ElSelect>
            </ElFormItem>
            <ElFormItem label="标题">
              <ElInput v-model="form.title" maxlength="64" show-word-limit />
            </ElFormItem>
            <ElFormItem v-if="isStructural" label="正文">
              <ElAlert
                type="info"
                :closable="false"
                show-icon
                title="此类章节由成册引擎按版式自动生成，无需填写正文；左侧为首叶示意，整本预览在智能排版。"
              />
            </ElFormItem>
            <ElFormItem v-else label="正文">
              <ArtWangEditor v-model="form.contentHtml" height="220px" />
            </ElFormItem>
          </ElForm>
        </div>
      </div>
      <template #footer>
        <ElButton @click="dialogVisible = false">取消</ElButton>
        <ElButton type="primary" :loading="saving" @click="save">保存</ElButton>
      </template>
    </ElDialog>
  </div>
</template>

<script setup lang="ts">
  import { ElButton, ElMessage, ElMessageBox } from 'element-plus'
  import { FamilyTreeVolume } from 'family-tree-chart'
  import type { FamilyNode, VolumePlan } from 'family-tree-chart'
  import {
    fetchChapterList,
    fetchCreateChapter,
    fetchDeleteChapter,
    fetchReorderChapters,
    fetchUpdateChapter
  } from '@/api/chapter'
  import { fetchGenealogyProject } from '@/api/genealogy'
  import { fetchPersonList } from '@/api/person'
  import { fetchRelationList } from '@/api/relationship'
  import { CHAPTER_TYPE_LABELS, isStructuralChapterType } from '@/constants/chapter'
  import { useGenealogyStore } from '@/store/modules/genealogy'
  import { buildFamilyTree } from '@/utils/genealogy/family-tree'
  import { buildChapterDraftPlan } from '@/utils/genealogy/volume-plan'
  import type { ColumnOption } from '@/types'

  defineOptions({ name: 'ChapterListTab' })

  const props = defineProps<{ genealogyId: number }>()

  const genealogyStore = useGenealogyStore()

  const loading = ref(false)
  const saving = ref(false)
  const list = ref<Api.Chapter.Item[]>([])
  const dialogVisible = ref(false)
  const editId = ref<number | null>(null)
  const typeLabels = CHAPTER_TYPE_LABELS
  const pagination = reactive({ current: 1, size: 10, total: 0 })

  const form = reactive<Api.Chapter.FormParams>({
    chapterType: 'preface',
    title: '',
    contentHtml: ''
  })

  /** 成册默认筒子页尺寸 · family-tree-chart A3 横版 */
  const VOLUME_PAGE_W = 1587
  const VOLUME_PAGE_H = 1123

  const previewLoading = ref(false)
  const previewReady = ref(false)
  const treeData = ref<FamilyNode | null>(null)
  const editionLabel = ref('')
  const previewPlan = ref<VolumePlan | null>(null)
  const previewKey = ref(0)
  const previewStageRef = ref<HTMLElement | null>(null)
  const previewScale = ref(0.28)

  const previewFitW = computed(() => Math.round(VOLUME_PAGE_W * previewScale.value))
  const previewFitH = computed(() => Math.round(VOLUME_PAGE_H * previewScale.value))

  const updatePreviewScale = () => {
    const el = previewStageRef.value
    if (!el) return
    const pad = 24
    const aw = Math.max(0, el.clientWidth - pad)
    const ah = Math.max(0, el.clientHeight - pad)
    if (aw <= 0 || ah <= 0) return
    previewScale.value = Math.min(aw / VOLUME_PAGE_W, ah / VOLUME_PAGE_H)
  }

  useResizeObserver(previewStageRef, () => updatePreviewScale())

  const isStructural = computed(() => isStructuralChapterType(form.chapterType))
  const needsTree = computed(
    () => form.chapterType === 'tree_diagram' || form.chapterType === 'register'
  )

  const bookTitle = computed(
    () => genealogyStore.currentGenealogyName || genealogyStore.current?.name || '族谱'
  )
  const clanName = computed(() => genealogyStore.current?.hallName || '')

  const previewEmptyText = computed(() => {
    if (needsTree.value && !treeData.value) {
      return '请先在信息管理录入人物并维护父子关系'
    }
    return '暂无法生成预览'
  })

  const onTypeChange = (type: Api.Chapter.ChapterType) => {
    const label = typeLabels[type]
    const knownTitles = new Set(Object.values(typeLabels))
    if (!form.title.trim() || knownTitles.has(form.title.trim())) {
      form.title = label
    }
  }

  const rebuildPreview = () => {
    if (!dialogVisible.value || !previewReady.value) return
    try {
      const plan = buildChapterDraftPlan({
        bookTitle: bookTitle.value,
        clanName: clanName.value,
        edition: editionLabel.value || undefined,
        tree: treeData.value,
        chapterType: form.chapterType,
        chapterTitle: form.title,
        contentHtml: form.contentHtml
      })
      previewPlan.value = plan
      previewKey.value += 1
      nextTick(() => updatePreviewScale())
    } catch (e: any) {
      previewPlan.value = null
      ElMessage.error(e?.message || '预览生成失败')
    }
  }

  const rebuildPreviewDebounced = useDebounceFn(rebuildPreview, 320)

  const loadPreviewContext = async () => {
    if (!props.genealogyId) return
    previewLoading.value = true
    previewReady.value = false
    try {
      const [personRes, rels, project] = await Promise.all([
        fetchPersonList({
          genealogyId: props.genealogyId,
          current: 1,
          size: 500,
          scope: 'active',
          lineageScope: 'all'
        }),
        fetchRelationList(props.genealogyId),
        fetchGenealogyProject(props.genealogyId).catch(() => null)
      ])
      treeData.value = buildFamilyTree(personRes.records, rels)
      const year = project?.yearGanZhi?.trim()
      editionLabel.value = year ? `${year}修` : ''
      previewReady.value = true
      rebuildPreview()
    } catch {
      treeData.value = null
      editionLabel.value = ''
      previewReady.value = true
      rebuildPreview()
    } finally {
      previewLoading.value = false
    }
  }

  const onDialogOpened = () => {
    nextTick(() => updatePreviewScale())
    loadPreviewContext()
  }

  watch(
    () => [form.chapterType, form.title, form.contentHtml] as const,
    () => {
      if (!dialogVisible.value) return
      rebuildPreviewDebounced()
    }
  )

  const slicePage = <T,>(rows: T[], page: { current: number; size: number; total: number }) => {
    page.total = rows.length
    const maxPage = Math.max(1, Math.ceil(rows.length / page.size) || 1)
    if (page.current > maxPage) page.current = maxPage
    const start = (page.current - 1) * page.size
    return rows.slice(start, start + page.size)
  }

  const pageRows = computed(() => slicePage(list.value, pagination))

  const fullIndexOf = (row: Api.Chapter.Item) => list.value.findIndex((c) => c.id === row.id)

  const columns = computed<ColumnOption[]>(() => [
    {
      prop: 'sortOrder',
      label: '序',
      width: 60,
      formatter: (row: Api.Chapter.Item) => row.sortOrder
    },
    {
      prop: 'chapterType',
      label: '类型',
      width: 110,
      formatter: (row: Api.Chapter.Item) => typeLabels[row.chapterType] || row.chapterType
    },
    {
      prop: 'title',
      label: '标题',
      minWidth: 160,
      formatter: (row: Api.Chapter.Item) => row.title
    },
    {
      prop: 'updatedAt',
      label: '更新时间',
      width: 160,
      formatter: (row: Api.Chapter.Item) => row.updatedAt
    },
    {
      prop: 'operation',
      label: '操作',
      width: 220,
      fixed: 'right',
      formatter: (row: Api.Chapter.Item) => {
        const idx = fullIndexOf(row)
        return h('div', { class: 'flex items-center gap-1 flex-wrap' }, [
          h(ElButton, { link: true, type: 'primary', onClick: () => openEdit(row) }, () => '编辑'),
          h(
            ElButton,
            { link: true, disabled: idx <= 0, onClick: () => move(row, -1) },
            () => '上移'
          ),
          h(
            ElButton,
            {
              link: true,
              disabled: idx < 0 || idx >= list.value.length - 1,
              onClick: () => move(row, 1)
            },
            () => '下移'
          ),
          h(ElButton, { link: true, type: 'danger', onClick: () => onDelete(row) }, () => '删除')
        ])
      }
    }
  ])

  const load = async () => {
    loading.value = true
    try {
      list.value = await fetchChapterList(props.genealogyId)
      pagination.total = list.value.length
    } catch (e: any) {
      ElMessage.error(e?.message || '加载失败')
    } finally {
      loading.value = false
    }
  }

  const onSizeChange = (size: number) => {
    pagination.size = size
    pagination.current = 1
  }
  const onPageChange = (page: number) => {
    pagination.current = page
  }

  const openCreate = () => {
    editId.value = null
    form.chapterType = 'preface'
    form.title = typeLabels.preface
    form.contentHtml = ''
    previewPlan.value = null
    previewReady.value = false
    dialogVisible.value = true
  }

  const openEdit = (row: Api.Chapter.Item) => {
    editId.value = row.id
    form.chapterType = row.chapterType
    form.title = row.title
    form.contentHtml = row.contentHtml
    previewPlan.value = null
    previewReady.value = false
    dialogVisible.value = true
  }

  const save = async () => {
    if (!form.title.trim()) {
      ElMessage.warning('请填写标题')
      return
    }
    saving.value = true
    try {
      if (editId.value) {
        await fetchUpdateChapter(editId.value, { ...form })
      } else {
        await fetchCreateChapter(props.genealogyId, { ...form })
      }
      ElMessage.success('已保存')
      dialogVisible.value = false
      load()
    } catch (e: any) {
      ElMessage.error(e?.message || '保存失败')
    } finally {
      saving.value = false
    }
  }

  const move = async (row: Api.Chapter.Item, delta: number) => {
    const ids = list.value.map((c) => c.id)
    const idx = ids.indexOf(row.id)
    const target = idx + delta
    if (target < 0 || target >= ids.length) return
    ;[ids[idx], ids[target]] = [ids[target], ids[idx]]
    list.value = await fetchReorderChapters(props.genealogyId, ids)
    pagination.total = list.value.length
  }

  const onDelete = async (row: Api.Chapter.Item) => {
    try {
      await ElMessageBox.confirm(`删除章节「${row.title}」？`, '提示', { type: 'warning' })
      await fetchDeleteChapter(row.id)
      ElMessage.success('已删除')
      load()
    } catch (e: any) {
      if (e === 'cancel' || e === 'close') return
      ElMessage.error(e?.message || '删除失败')
    }
  }

  watch(
    () => props.genealogyId,
    () => {
      pagination.current = 1
      load()
    },
    { immediate: true }
  )
</script>

<style scoped lang="scss">
  .compose-pane {
    display: flex;
    flex-direction: column;
    height: 100%;
    min-height: 0;
  }

  .compose-pane__table {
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
    }
  }

  .chapter-dialog-layout {
    display: grid;
    grid-template-columns: minmax(280px, 1fr) minmax(320px, 1fr);
    gap: 16px;
    min-height: 0;
  }

  .chapter-dialog-preview {
    display: flex;
    flex-direction: column;
    min-width: 0;
    min-height: 0;
  }

  .chapter-dialog-preview__head {
    display: flex;
    align-items: baseline;
    justify-content: space-between;
    gap: 8px;
    margin-bottom: 8px;
    font-size: 13px;
    font-weight: 600;
    color: var(--el-text-color-primary);
  }

  .chapter-dialog-preview__hint {
    font-size: 12px;
    font-weight: 400;
    color: var(--el-text-color-secondary);
  }

  .chapter-dialog-preview__stage {
    display: flex;
    flex: 1;
    align-items: center;
    justify-content: center;
    min-height: 360px;
    max-height: min(52vh, 520px);
    overflow: hidden;
    padding: 12px;
    border: 1px solid var(--art-card-border, var(--el-border-color-lighter));
    border-radius: 8px;
    background: #faf8f5;
  }

  .chapter-dialog-form {
    min-width: 0;
  }

  .chapter-preview-fit {
    position: relative;
    flex-shrink: 0;
    overflow: hidden;
    box-shadow: 0 6px 18px rgb(74 50 34 / 12%);
    background: #fffdf7;
  }

  .chapter-preview-scaler {
    transform-origin: top left;
    pointer-events: none;
  }

  .chapter-preview-book {
    display: block;
  }

  /* 覆盖库内 fit-content，避免弹窗被原纸 1587px 撑破 */
  .chapter-preview-book :deep(.ftc-volume) {
    display: block !important;
    width: auto !important;
    min-width: 0 !important;
    margin: 0 !important;
    padding: 0 !important;
    gap: 0 !important;
    background: none !important;
  }

  /* 弹窗内只展示首叶，其余叶隐藏 */
  .chapter-preview-book :deep(.ftc-volume-page:not(:first-child)) {
    display: none !important;
  }

  .chapter-preview-book :deep(.ftc-volume-page) {
    box-shadow: none !important;
  }

  .chapter-preview-book :deep(.ftc-volume-svg) {
    display: block;
  }

  @media (max-width: 900px) {
    .chapter-dialog-layout {
      grid-template-columns: 1fr;
    }

    .chapter-dialog-preview__stage {
      min-height: 240px;
      max-height: 40vh;
    }
  }
</style>
