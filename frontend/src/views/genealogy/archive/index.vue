<!-- 发布归档 · 产品文档 §3.4 页面 09；全高对齐 StageShell -->
<template>
  <div class="genealogy-archive art-full-height">
    <StageFlowActions class="shrink-0" :page-stage="5" />

    <div class="art-card p-5 flex-1 min-h-0 overflow-auto">
      <ElTabs v-model="activeTab">
        <ElTabPane label="归档操作" name="publish">
          <div class="flex items-center gap-1 mb-3 text-sm text-g-600">
            <span>发布归档</span>
            <PageTipIcon
              content="归档封存的是当期定稿快照；日常管理区活数据仍可继续维护。归档前须完成版式锁定。"
            />
          </div>
          <ElForm label-position="top" class="max-w-md">
            <ElFormItem label="公示范围">
              <ElRadioGroup v-model="privacy">
                <ElRadio :value="1">完全私密</ElRadio>
                <ElRadio :value="2">仅族内可见</ElRadio>
                <ElRadio :value="3">全网公开</ElRadio>
              </ElRadioGroup>
            </ElFormItem>
            <ElButton type="primary" :loading="publishing" v-ripple @click="onPublish">
              执行发布归档
            </ElButton>
          </ElForm>
        </ElTabPane>

        <ElTabPane label="定稿成册" name="volume">
          <div class="flex items-center gap-1 mb-3 text-sm text-g-600">
            <span>定稿成册下载与打印</span>
            <PageTipIcon
              content="成册预览与生成在「智能排版」；此处提供已生成印刷 PDF 的下载与打印，供颁谱典藏使用。"
            />
          </div>
          <p class="text-xs text-g-500 mb-3">
            若尚无文件，请先到智能排版锁定版式并生成印刷版 PDF。
            <ElButton link type="primary" @click="goLayout">前往智能排版</ElButton>
          </p>
          <ElEmpty v-if="!donePdfJobs.length" description="暂无已完成的定稿 PDF" />
          <ElTable v-else :data="donePdfJobs" stripe>
            <ElTableColumn prop="id" label="任务ID" width="120" />
            <ElTableColumn prop="createdAt" label="生成时间" width="170" />
            <ElTableColumn prop="finishedAt" label="完成时间" width="170">
              <template #default="{ row }">
                {{ row.finishedAt || '—' }}
              </template>
            </ElTableColumn>
            <ElTableColumn label="状态" width="90">
              <template #default>已完成</template>
            </ElTableColumn>
            <ElTableColumn label="操作" width="180" fixed="right">
              <template #default="{ row }">
                <ElButton link type="primary" :disabled="!row.downloadUrl" @click="onDownload(row)">
                  下载
                </ElButton>
                <ElButton link type="primary" :disabled="!row.downloadUrl" @click="onPrint(row)">
                  打印
                </ElButton>
              </template>
            </ElTableColumn>
          </ElTable>
        </ElTabPane>

        <ElTabPane label="版本快照" name="snapshot">
          <div v-if="isOpsAdmin" class="mb-3 text-xs text-g-500">
            运营管理员可强制删除已归档修谱项目（含快照）；不删除族谱活数据。
          </div>
          <ElEmpty v-if="!snapshots.length" description="暂无归档版本" />
          <ElTable v-else :data="snapshots" stripe>
            <ElTableColumn prop="batchNo" label="批次" width="70" />
            <ElTableColumn prop="title" label="标题" min-width="160" />
            <ElTableColumn label="版式" width="90">
              <template #default>牒记式</template>
            </ElTableColumn>
            <ElTableColumn prop="pageCount" label="页数" width="70" />
            <ElTableColumn prop="personCount" label="人物" width="70" />
            <ElTableColumn prop="createdAt" label="归档时间" width="160" />
            <ElTableColumn prop="summary" label="概况" min-width="180" show-overflow-tooltip />
            <ElTableColumn v-if="isOpsAdmin" label="操作" width="120" fixed="right">
              <template #default="{ row }">
                <ElButton
                  link
                  type="danger"
                  :loading="deletingId === rowDeleteKey(row)"
                  :disabled="!rowProjectId(row)"
                  @click="onDeleteArchived(row)"
                >
                  强制删除
                </ElButton>
              </template>
            </ElTableColumn>
          </ElTable>
        </ElTabPane>

        <ElTabPane label="版本对比" name="compare" disabled>
          <ElEmpty description="V1.5 上线" />
        </ElTabPane>

        <ElTabPane label="续修发起" name="renew" disabled>
          <ElEmpty description="V1.5 上线（数据模型已预留）" />
        </ElTabPane>
      </ElTabs>
    </div>
  </div>
</template>

<script setup lang="ts">
  import { ElMessage, ElMessageBox } from 'element-plus'
  import { useRoute, useRouter } from 'vue-router'
  import { useGenealogyContext } from '@/hooks/core/useGenealogyContext'
  import { useGenealogyStore } from '@/store/modules/genealogy'
  import { useUserStore } from '@/store/modules/user'
  import {
    fetchDeleteArchivedProject,
    fetchLayoutState,
    fetchPublishArchive,
    fetchSnapshots
  } from '@/api/workflow'
  import { downloadAuthedFile, openAuthedPdf } from '@/utils/download'
  import StageFlowActions from '@/components/business/stage-flow-actions/index.vue'

  defineOptions({ name: 'GenealogyArchive' })

  useGenealogyContext()

  const route = useRoute()
  const router = useRouter()
  const genealogyStore = useGenealogyStore()
  const userStore = useUserStore()
  const genealogyId = computed(() => Number(route.params.id) || 0)

  const activeTab = ref('publish')
  const publishing = ref(false)
  const deletingId = ref<number | null>(null)
  const privacy = ref<Api.Genealogy.Privacy>(2)
  const snapshots = ref<Api.Archive.Snapshot[]>([])
  const pdfJobs = ref<Api.Layout.PdfJob[]>([])

  const isOpsAdmin = computed(() => {
    const roles = userStore.getUserInfo?.roles || []
    return roles.some((r) => String(r).toUpperCase() === 'R_ADMIN')
  })

  const donePdfJobs = computed(() =>
    (pdfJobs.value || []).filter((j) => j.status === 'done' && j.downloadUrl)
  )

  const rowProjectId = (row: Api.Archive.Snapshot) => row.projectId || row.id
  const rowDeleteKey = (row: Api.Archive.Snapshot) => rowProjectId(row)

  const load = async () => {
    if (!genealogyId.value) return
    const [snaps, layout] = await Promise.all([
      fetchSnapshots(genealogyId.value),
      fetchLayoutState(genealogyId.value).catch(() => null)
    ])
    snapshots.value = snaps
    pdfJobs.value = layout?.pdfJobs || []
  }

  const goLayout = () => {
    if (!genealogyId.value) return
    router.push(`/g/${genealogyId.value}/layout`)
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

  const onPrint = async (row: Api.Layout.PdfJob) => {
    if (!row.downloadUrl) {
      ElMessage.warning('打印地址未就绪')
      return
    }
    try {
      await openAuthedPdf(row.downloadUrl, { print: true })
    } catch (e: any) {
      ElMessage.error(e?.message || '打开失败')
    }
  }

  const onPublish = async () => {
    try {
      await ElMessageBox.confirm(
        '确认发布归档？归档后当前版本只读封存，不可回退编辑。',
        '发布归档',
        { type: 'warning', confirmButtonText: '确认归档' }
      )
      publishing.value = true
      const name = genealogyStore.currentGenealogyName || '族谱'
      const snap = await fetchPublishArchive(genealogyId.value, privacy.value, name)
      ElMessage.success(`已归档：${snap.title}`)
      activeTab.value = 'snapshot'
      load()
    } catch (e: any) {
      if (e === 'cancel' || e === 'close') return
      ElMessage.error(e?.message || '归档失败')
    } finally {
      publishing.value = false
    }
  }

  const onDeleteArchived = async (row: Api.Archive.Snapshot) => {
    const projectId = rowProjectId(row)
    if (!projectId) {
      ElMessage.warning('缺少修谱项目编号，无法删除')
      return
    }
    try {
      await ElMessageBox.confirm(
        `确认强制删除「${row.title}」？将删除该已归档修谱项目及其版本快照，不可恢复；族谱活数据（人物/关系）不受影响。`,
        '运营强制删除',
        { type: 'warning', confirmButtonText: '确认删除', confirmButtonClass: 'el-button--danger' }
      )
      deletingId.value = projectId
      await fetchDeleteArchivedProject(genealogyId.value, projectId)
      ElMessage.success('已删除归档项目')
      await load()
    } catch (e: any) {
      if (e === 'cancel' || e === 'close') return
      ElMessage.error(e?.message || '删除失败')
    } finally {
      deletingId.value = null
    }
  }

  watch(genealogyId, load, { immediate: true })
</script>
