<!-- 智能排版 · v3.1.6 §3.4 · MVP 仅牒记式；全高对齐 StageShell -->
<template>
  <div class="genealogy-layout art-full-height">
    <StageFlowActions class="shrink-0" :page-stage="4" />

    <div class="flex-cb flex-wrap gap-2 mb-3 shrink-0">
      <div class="flex items-center gap-2 flex-wrap">
        <ElTag :type="layout.locked ? 'success' : 'warning'" size="small">
          {{ layout.locked ? '版式已锁定' : '未锁定' }}
        </ElTag>
        <ElTag v-if="isDirty" type="danger" size="small">活数据已变更</ElTag>
      </div>
    </div>

    <ElAlert
      v-if="isDirty"
      class="mb-3! shrink-0"
      type="error"
      :closable="false"
      title="活数据已变更，排版需刷新。禁止 PDF 导出，直至确认纳入或回校对终审。"
    >
      <template #default>
        <div class="mt-2 flex flex-wrap gap-2">
          <ElButton size="small" @click="onRefreshSync">刷新同步</ElButton>
          <ElButton
            v-if="isSimple"
            size="small"
            type="primary"
            :loading="confirming"
            @click="onSimpleConfirm"
          >
            确认纳入（简易模式）
          </ElButton>
          <ElButton v-else size="small" type="primary" @click="goReview"> 回校对重新终审 </ElButton>
        </div>
      </template>
    </ElAlert>

    <div class="layout-main art-card p-5">
      <ElTabs v-model="activeTab" class="layout-tabs">
        <ElTabPane label="成册预览" name="smart">
          <div class="layout-smart-pane">
            <div class="layout-toolbar shrink-0">
              <ElRadioGroup v-model="selectedType" :disabled="layout.locked" @change="onTypeChange">
                <ElRadioButton value="dieji">牒记式</ElRadioButton>
                <ElRadioButton value="sushi" disabled>苏式（Spike）</ElRadioButton>
                <ElRadioButton value="oushi" disabled>欧式（V1.5）</ElRadioButton>
                <ElRadioButton value="baota" disabled>宝塔式（V1.5）</ElRadioButton>
              </ElRadioGroup>
              <ElButton :loading="previewLoading" @click="loadPreview">
                <ArtSvgIcon icon="ri:refresh-line" class="mr-1" />
                刷新预览
              </ElButton>
              <PageTipIcon
                content="成册篇目完全以内容编排「谱书章节」为准：仅显示你已添加并排好序的章节（封面、扉页、总目、世系图、世系录等均需自行添加）。生成 PDF 在「PDF导出」，下载打印在颁谱典藏。"
              />
            </div>

            <div class="layout-preview-row">
              <div
                v-loading="previewLoading"
                class="dieji-book-wrap"
                :class="{ 'is-dirty': isDirty }"
              >
                <FamilyTreeVolume
                  v-if="volumePlan"
                  ref="volumeRef"
                  class="dieji-family-book"
                  :style="volumePageCssVars"
                  :plan="volumePlan"
                />
                <ElEmpty
                  v-else-if="!previewLoading"
                  class="py-16"
                  :description="previewEmptyText"
                />
              </div>
              <VolumeOptionsPanel
                v-model="volumeOptions"
                :locked="layout.locked"
                :saving="savingVolume"
                :chapter-types="volumeChapterTypes"
                @change="onVolumeOptionsChange"
                @save="onSaveVolumeOptions"
              />
            </div>
          </div>
        </ElTabPane>

        <ElTabPane label="版式锁定" name="lock">
          <div class="layout-scroll-pane">
            <div class="flex items-center gap-1 mb-3 text-sm text-g-600">
              <span>版式锁定</span>
              <PageTipIcon
                content="锁定后禁止内容修改；若需改内容须解锁并回退至校对（简易模式可在本页确认纳入）。"
              />
            </div>
            <p class="text-sm text-g-600 mb-2">预估页数：{{ layout.pageCount }}</p>
            <p class="text-sm text-g-600 mb-4">锁定时间：{{ layout.lockedAt || '—' }}</p>
            <div class="flex gap-2">
              <ElButton
                type="primary"
                :disabled="layout.locked || subBlocked"
                :loading="locking"
                v-ripple
                @click="onLock"
              >
                锁定版式
              </ElButton>
              <ElButton
                type="danger"
                plain
                :disabled="!layout.locked"
                :loading="locking"
                @click="onUnlock"
              >
                解锁并回退校对态
              </ElButton>
            </div>
          </div>
        </ElTabPane>

        <ElTabPane label="PDF导出" name="pdf">
          <div class="layout-scroll-pane">
            <ElAlert
              v-if="subBlocked"
              class="mb-4!"
              type="error"
              :closable="false"
              :title="subBlockReason"
            >
              <ElButton
                class="mt-2"
                type="primary"
                size="small"
                @click="mittBus.emit('openSubscription', 'purchase')"
              >
                前往订阅中心
              </ElButton>
            </ElAlert>
            <div v-if="!subBlocked" class="flex items-center gap-1 mb-3 text-sm text-g-600">
              <span>导出须知</span>
              <PageTipIcon
                content="须先锁定版式；导出将按成册预览同源页生成完整多页 PDF（Playwright）。需本机启动 pdf-worker。生成后可在本页或颁谱典藏下载。"
              />
            </div>
            <ElButton
              type="primary"
              :disabled="!layout.locked || isDirty || exportBlocked || subBlocked"
              :loading="creatingPdf"
              v-ripple
              @click="onCreatePdf"
            >
              生成印刷版 PDF
            </ElButton>
            <p v-if="exportBlocked" class="mt-2 text-xs text-warning">
              存在未审核或待整改人物，请先校对（标准）或确认纳入（简易）
            </p>

            <ElTable class="mt-4" :data="layout.pdfJobs" stripe>
              <ElTableColumn prop="id" label="任务ID" width="120" />
              <ElTableColumn prop="createdAt" label="创建时间" width="160" />
              <ElTableColumn label="进度" min-width="180">
                <template #default="{ row }">
                  <ElProgress
                    :percentage="row.progress"
                    :status="row.status === 'done' ? 'success' : undefined"
                  />
                </template>
              </ElTableColumn>
              <ElTableColumn label="状态" width="90">
                <template #default="{ row }">
                  {{ row.status === 'done' ? '完成' : row.status === 'failed' ? '失败' : '生成中' }}
                </template>
              </ElTableColumn>
              <ElTableColumn label="操作" width="120">
                <template #default="{ row }">
                  <ElButton
                    v-if="row.status === 'done'"
                    link
                    type="primary"
                    @click="onDownload(row)"
                  >
                    下载
                  </ElButton>
                </template>
              </ElTableColumn>
            </ElTable>
          </div>
        </ElTabPane>
      </ElTabs>
    </div>
  </div>
</template>

<script setup lang="ts">
  import { ElMessage, ElMessageBox } from 'element-plus'
  import { FamilyTreeVolume } from 'family-tree-chart'
  import type { FamilyNode, VolumePlan } from 'family-tree-chart'
  import 'family-tree-chart/style.css'
  import { useRoute, useRouter } from 'vue-router'
  import { useGenealogyContext } from '@/hooks/core/useGenealogyContext'
  import { useGenealogyStore } from '@/store/modules/genealogy'
  import {
    fetchConfirmDirty,
    fetchCreatePdfJob,
    fetchLayoutState,
    fetchLockLayout,
    fetchPendingReview,
    fetchSaveVolumeConfig,
    fetchSetLayoutType,
    fetchUnlockLayout
  } from '@/api/workflow'
  import { fetchGenealogyProject } from '@/api/genealogy'
  import { fetchChapterList } from '@/api/chapter'
  import { fetchPersonList } from '@/api/person'
  import { fetchRelationList } from '@/api/relationship'
  import { buildFamilyTree } from '@/utils/genealogy/family-tree'
  import { buildVolumePlan } from '@/utils/genealogy/volume-plan'
  import {
    normalizeVolumeOptions,
    VOLUME_PAPER_PRESETS,
    type VolumeLayoutOptions
  } from '@/utils/genealogy/volume-options'
  import { isWorkflowMockEnabled } from '@/mock/auth'
  import { hasBlockingReviewStatus } from '@/mock/person'
  import { useSubscriptionGuard } from '@/hooks/core/useSubscriptionGuard'
  import { mittBus } from '@/utils/sys'
  import { downloadAuthedFile } from '@/utils/download'
  import ArtSvgIcon from '@/components/core/base/art-svg-icon/index.vue'
  import StageFlowActions from '@/components/business/stage-flow-actions/index.vue'
  import VolumeOptionsPanel from './modules/volume-options-panel.vue'
  import type { LayoutState } from '@/mock/workflow'

  defineOptions({ name: 'GenealogyLayout' })

  useGenealogyContext()

  const route = useRoute()
  const router = useRouter()
  const genealogyStore = useGenealogyStore()
  const genealogyId = computed(() => Number(route.params.id) || 0)
  const isSimple = computed(() => genealogyStore.currentMode === 'simple')
  const isDirty = computed(() => (genealogyStore.current?.layoutDirty ?? 0) === 1)
  const exportBlocked = ref(false)
  const {
    expired,
    quotaExhausted,
    canExportPdf,
    summary,
    refresh: refreshSubscription
  } = useSubscriptionGuard()

  const subBlocked = computed(() => expired.value || quotaExhausted.value || !canExportPdf.value)
  const subBlockReason = computed(() => {
    if (expired.value) return '订阅已过期，禁止排版定稿与 PDF 导出，请续费。'
    if (quotaExhausted.value) return '人物额度已用尽，禁止排版定稿与 PDF 导出，请扩容。'
    if (summary.value && !summary.value.allowPdfExport) {
      return '当前试用套餐仅支持预览，升级基础/专业套餐后可导出印刷版 PDF。'
    }
    return '当前无法导出，请检查订阅状态。'
  })

  const activeTab = ref('smart')
  const locking = ref(false)
  const creatingPdf = ref(false)
  const confirming = ref(false)
  const previewLoading = ref(false)
  const selectedType = ref<Api.Layout.LayoutType>('dieji')
  const treeData = ref<FamilyNode | null>(null)
  const chapters = ref<Api.Chapter.Item[]>([])
  const volumeChapterTypes = computed(() => chapters.value.map((ch) => ch.chapterType))
  const volumePlan = ref<VolumePlan | null>(null)
  const volumeRef = ref<{
    result?: { totalLeaves?: number } | { value?: { totalLeaves?: number } }
    getPageSvg: (index: number) => string
  } | null>(null)
  const projectYearGanZhi = ref('')
  const volumeOptions = ref<VolumeLayoutOptions>(normalizeVolumeOptions(null))
  const savingVolume = ref(false)
  const layout = ref<LayoutState>({
    layoutType: 'dieji',
    locked: false,
    pageCount: 0,
    pdfJobs: []
  })

  const exportPageSize = computed(() => VOLUME_PAPER_PRESETS[volumeOptions.value.paper])

  /** 预览页按纸张比例缩放，避免 SVG 固有 1123px 高度撑出「假空白」 */
  const volumePageCssVars = computed(() => ({
    '--ftc-page-w': String(exportPageSize.value.pageWidth),
    '--ftc-page-h': String(exportPageSize.value.pageHeight)
  }))

  const bookTitle = computed(
    () => genealogyStore.currentGenealogyName || genealogyStore.current?.name || '族谱'
  )
  const clanName = computed(() => genealogyStore.current?.hallName || '')
  const editionLabel = computed(() => {
    const year = projectYearGanZhi.value?.trim()
    return year ? `${year}修` : undefined
  })

  const previewEmptyText = computed(() => {
    if (!treeData.value) {
      return '暂无世系可排，请先在信息管理录入人物并维护父子关系'
    }
    if (!chapters.value.length) {
      return '尚未添加谱书章节，请先在内容编排按需添加封面、谱序、世系图等章节'
    }
    return '成册预览暂不可用'
  })

  const refreshExportGate = async () => {
    if (!genealogyId.value) {
      exportBlocked.value = false
      return
    }
    if (isWorkflowMockEnabled()) {
      exportBlocked.value = hasBlockingReviewStatus(genealogyId.value)
      return
    }
    try {
      const pending = await fetchPendingReview(genealogyId.value)
      exportBlocked.value = pending.length > 0
    } catch {
      exportBlocked.value = false
    }
  }

  const load = async () => {
    if (!genealogyId.value) return
    await genealogyStore.refreshFromServer(genealogyId.value)
    const [layoutState, project] = await Promise.all([
      fetchLayoutState(genealogyId.value),
      fetchGenealogyProject(genealogyId.value).catch(() => null)
    ])
    layout.value = layoutState
    selectedType.value = layout.value.layoutType
    projectYearGanZhi.value = project?.yearGanZhi || ''
    volumeOptions.value = normalizeVolumeOptions(project?.volumeConfig)
    await loadPreview()
    refreshExportGate()
  }

  const rebuildVolumePlan = () => {
    if (!treeData.value || !chapters.value.length) {
      volumePlan.value = null
      return
    }
    try {
      volumePlan.value = buildVolumePlan({
        title: bookTitle.value,
        clanName: clanName.value,
        edition: editionLabel.value,
        tree: treeData.value,
        chapters: chapters.value,
        options: volumeOptions.value
      })
    } catch (e: any) {
      volumePlan.value = null
      ElMessage.error(e?.message || '成册计划装配失败')
    }
  }

  const onVolumeOptionsChange = () => {
    rebuildVolumePlan()
  }

  const onSaveVolumeOptions = async (opts: VolumeLayoutOptions) => {
    savingVolume.value = true
    const submitted = normalizeVolumeOptions(opts)
    try {
      const saved = await fetchSaveVolumeConfig(genealogyId.value, submitted)
      const fromServer = saved?.volumeConfig
      // 边距等以服务端钳制为准；字体/装订等以本次提交为准（旧后端可能不回传 font 字段）
      volumeOptions.value = normalizeVolumeOptions({
        ...submitted,
        ...(fromServer || {}),
        geometryUnit: 'mm',
        bodyFontFamily: submitted.bodyFontFamily,
        titleFontFamily: submitted.titleFontFamily,
        bindingType: submitted.bindingType,
        bindingOffset: submitted.bindingOffset,
        stapleCount: submitted.stapleCount,
        sewingHoles: submitted.sewingHoles,
        bodySize: submitted.bodySize,
        headingSize: submitted.headingSize,
        punctEnable: submitted.punctEnable,
        punctColor: submitted.punctColor,
        tocMaxLevel: submitted.tocMaxLevel,
        compiler: submitted.compiler,
        compileDate: submitted.compileDate,
        tree: submitted.tree,
        register: submitted.register,
        paper: submitted.paper
      })
      rebuildVolumePlan()
      ElMessage.success('版式参数已保存')
    } catch (e: any) {
      ElMessage.error(e?.message || '保存失败')
    } finally {
      savingVolume.value = false
    }
  }

  const loadPreview = async () => {
    if (!genealogyId.value) return
    previewLoading.value = true
    try {
      const [personRes, rels, chapterList] = await Promise.all([
        fetchPersonList({
          genealogyId: genealogyId.value,
          current: 1,
          size: 500,
          scope: 'active',
          lineageScope: 'all'
        }),
        fetchRelationList(genealogyId.value),
        fetchChapterList(genealogyId.value).catch(() => [] as Api.Chapter.Item[])
      ])
      treeData.value = buildFamilyTree(personRes.records, rels)
      chapters.value = chapterList || []
      rebuildVolumePlan()
    } catch (e: any) {
      treeData.value = null
      volumePlan.value = null
      ElMessage.error(e?.message || '加载成册预览失败')
    } finally {
      previewLoading.value = false
    }
  }

  const onTypeChange = async (val: string | number | boolean | undefined) => {
    try {
      await fetchSetLayoutType(genealogyId.value, val as Api.Layout.LayoutType)
      ElMessage.success('已切换版式')
      load()
    } catch (e: any) {
      selectedType.value = 'dieji'
      ElMessage.error(e?.message || '切换失败')
    }
  }

  const onLock = async () => {
    locking.value = true
    try {
      layout.value = await fetchLockLayout(genealogyId.value)
      ElMessage.success('版式已锁定，可导出 PDF 或推进归档')
    } catch (e: any) {
      ElMessage.error(e?.message || '锁定失败')
    } finally {
      locking.value = false
    }
  }

  const onUnlock = async () => {
    try {
      await ElMessageBox.confirm(
        '解锁将取消终审放行状态，标准模式需重新终审。是否继续？',
        '解锁版式',
        { type: 'warning' }
      )
      locking.value = true
      layout.value = await fetchUnlockLayout(genealogyId.value)
      if (genealogyStore.currentMode === 'standard') {
        await genealogyStore.setStage(3, true)
      }
      ElMessage.success('已解锁')
    } catch (e: any) {
      if (e === 'cancel' || e === 'close') return
      ElMessage.error(e?.message || '解锁失败')
    } finally {
      locking.value = false
    }
  }

  const onRefreshSync = async () => {
    await loadPreview()
    ElMessage.success('已重新拉取活数据预览（脏标记需确认纳入或回校对后方可清除）')
  }

  const onSimpleConfirm = async () => {
    confirming.value = true
    try {
      await fetchConfirmDirty(genealogyId.value)
      await genealogyStore.refreshFromServer(genealogyId.value)
      await refreshExportGate()
      ElMessage.success('已确认纳入，可导出 PDF')
    } catch (e: any) {
      ElMessage.error(e?.message || '确认失败')
    } finally {
      confirming.value = false
    }
  }

  const goReview = () => {
    router.push(`/g/${genealogyId.value}/review`)
  }

  const waitMs = (ms: number) => new Promise((resolve) => setTimeout(resolve, ms))

  /** 采集成册各叶 SVG，与预览同源 */
  const collectSvgPages = async (): Promise<string[]> => {
    await loadPreview()
    if (!volumePlan.value) {
      throw new Error('暂无成册可导出，请先在内容编排添加章节并刷新预览')
    }
    activeTab.value = 'smart'
    await nextTick()
    await waitMs(700)
    const inst = volumeRef.value
    if (!inst?.getPageSvg) {
      throw new Error('成册组件未就绪，请稍候再试')
    }
    const raw = inst.result as any
    const total = Number(raw?.totalLeaves ?? raw?.value?.totalLeaves ?? 0)
    if (!total || total < 1) {
      throw new Error('成册页数为 0，请检查预览')
    }
    const pages: string[] = []
    for (let i = 0; i < total; i++) {
      pages.push(inst.getPageSvg(i))
    }
    return pages
  }

  const onCreatePdf = async () => {
    if (subBlocked.value) {
      ElMessage.warning(subBlockReason.value)
      return
    }
    if (isDirty.value) {
      ElMessage.warning('活数据已变更，请先确认纳入或回校对')
      return
    }
    if (exportBlocked.value) {
      ElMessage.warning('存在未审核或待整改人物')
      return
    }
    creatingPdf.value = true
    try {
      const svgPages = await collectSvgPages()
      await fetchCreatePdfJob(genealogyId.value, {
        svgPages,
        pageWidthPx: exportPageSize.value.pageWidth,
        pageHeightPx: exportPageSize.value.pageHeight
      })
      ElMessage.success('已生成印刷版 PDF')
      layout.value = await fetchLayoutState(genealogyId.value)
    } catch (e: any) {
      ElMessage.error(e?.message || '创建失败')
    } finally {
      creatingPdf.value = false
    }
  }

  const onDownload = async (row: Api.Layout.PdfJob) => {
    if (!row.downloadUrl) {
      ElMessage.warning('下载地址未就绪')
      return
    }
    try {
      await downloadAuthedFile(row.downloadUrl, `export-${row.id}.pdf`)
    } catch (e: any) {
      ElMessage.error(e?.message || '下载失败')
    }
  }

  watch(genealogyId, load, { immediate: true })
  onMounted(refreshSubscription)
</script>

<style scoped lang="scss">
  .genealogy-layout {
    display: flex;
    flex-direction: column;
    min-height: 0;
  }

  .layout-main {
    flex: 1;
    min-height: 0;
    display: flex;
    flex-direction: column;
    overflow: hidden;
  }

  .layout-tabs {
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

  .layout-smart-pane {
    display: flex;
    flex-direction: column;
    height: 100%;
    min-height: 0;
  }

  /* 图二：Tab 下工具条固定，不随谱书预览滚动 */
  .layout-toolbar {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: 8px;
    margin-bottom: 12px;
  }

  .layout-preview-row {
    display: flex;
    flex: 1;
    min-height: 0;
    gap: 12px;
  }

  @media (max-width: 960px) {
    .layout-preview-row {
      flex-direction: column;
    }
  }

  .layout-scroll-pane {
    height: 100%;
    min-height: 0;
    overflow: auto;
  }

  .dieji-book-wrap {
    flex: 1;
    min-width: 0;
    min-height: 0;
    width: auto;
    overflow: auto;
    padding: 0;
    border: 1px solid var(--art-card-border);
    border-radius: 8px;
    /* 与 family-tree-chart 默认卷册底色一致，叶间缝才看得清 */
    background: #f4efe6;

    &.is-dirty {
      outline: 2px solid color-mix(in srgb, var(--el-color-danger) 40%, transparent);
    }
  }

  .dieji-family-book {
    display: block;
    width: 100%;
  }

  /*
   * 库 CSS 后半段把 .ftc-volume 的 gap/padding 置 0（打印用），且页节点带 inline 宽高。
   * 预览用「每叶 margin-bottom」拉开，避免 shorthand margin 冲掉间距。
   */
  .dieji-book-wrap :deep(.ftc-volume),
  .dieji-book-wrap :deep(.ftc-book) {
    display: block !important;
    width: 100% !important;
    min-width: 0 !important;
    margin: 0 !important;
    padding: 20px 16px !important;
    background: #f4efe6 !important;
  }

  .dieji-book-wrap :deep(.ftc-volume-page),
  .dieji-book-wrap :deep(.ftc-book-page) {
    box-sizing: border-box;
    display: block !important;
    width: 100% !important;
    max-width: 100% !important;
    /* 覆盖组件 inline height:1123px，按比例缩放 */
    height: auto !important;
    aspect-ratio: var(--ftc-page-w, 1587) / var(--ftc-page-h, 1123);
    max-height: none !important;
    margin-top: 0 !important;
    margin-right: 0 !important;
    margin-left: 0 !important;
    margin-bottom: 40px !important;
    line-height: 0;
    overflow: hidden;
    background: #fffdf7 !important;
    box-shadow: 0 6px 22px rgb(0 0 0 / 14%) !important;
    break-after: auto !important;
    page-break-after: auto !important;
  }

  .dieji-book-wrap :deep(.ftc-volume-page:last-child),
  .dieji-book-wrap :deep(.ftc-book-page:last-child) {
    margin-bottom: 0 !important;
  }

  .dieji-book-wrap :deep(.ftc-volume-svg),
  .dieji-book-wrap :deep(.ftc-book-svg) {
    display: block !important;
    width: 100% !important;
    max-width: 100% !important;
    height: 100% !important;
    max-height: 100% !important;
    background: #fffdf7;
  }
</style>
