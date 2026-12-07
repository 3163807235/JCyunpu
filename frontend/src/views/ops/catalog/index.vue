<!-- 商品配置 / 调价 · §2.3 后台页面 04 Tab1；列表行内编辑 + 操作列保存/上下架 -->
<template>
  <div class="ops-catalog art-full-height art-page-view flex flex-col min-h-0">
    <ElCard shadow="never" class="art-table-card flex-1 min-h-0 !mt-0 overflow-hidden">
      <!-- 双表页不接列设置；其余为脚手架默认工具（刷新/行高/全屏/斑马纹等） -->
      <ArtTableHeader layout="refresh,size,fullscreen,settings" :loading="loading" @refresh="load">
        <template #left>
          <span v-if="updatedAt" class="text-xs text-g-500">上次更新 {{ updatedAt }}</span>
        </template>
      </ArtTableHeader>

      <div
        class="ops-catalog-body overflow-y-auto min-h-0 pr-1"
        style="max-height: calc(100% - 52px)"
      >
        <section class="mb-6">
          <h3 class="text-sm font-medium text-g-800 mb-3">年付套餐</h3>
          <ElTable
            v-loading="loading"
            :data="plans"
            class="w-full"
            :size="tableSize"
            :stripe="isZebra"
            :border="isBorder"
            :header-cell-style="headerCellStyle"
          >
            <ElTableColumn prop="planType" label="类型" width="120" />
            <ElTableColumn label="名称" min-width="140">
              <template #default="{ row }">
                <ElInput v-if="isPlanEditing(row)" v-model="planDraft!.name" maxlength="64" />
                <span v-else>{{ row.name }}</span>
              </template>
            </ElTableColumn>
            <ElTableColumn label="价格(元)" width="140">
              <template #default="{ row }">
                <ElInputNumber
                  v-if="isPlanEditing(row)"
                  v-model="planDraft!.price"
                  :min="0"
                  :max="999999"
                  :disabled="row.planType === 'trial'"
                  controls-position="right"
                  class="w-full!"
                />
                <span v-else>{{ row.price }}</span>
              </template>
            </ElTableColumn>
            <ElTableColumn label="周期(天)" width="120">
              <template #default="{ row }">
                <ElInputNumber
                  v-if="isPlanEditing(row)"
                  v-model="planDraft!.durationDays"
                  :min="1"
                  :max="3650"
                  controls-position="right"
                  class="w-full!"
                />
                <span v-else>{{ row.durationDays }}</span>
              </template>
            </ElTableColumn>
            <ElTableColumn label="人物额度" width="120">
              <template #default="{ row }">
                <ElInputNumber
                  v-if="isPlanEditing(row)"
                  v-model="planDraft!.personQuota"
                  :min="1"
                  :max="1000000"
                  controls-position="right"
                  class="w-full!"
                />
                <span v-else>{{ row.personQuota }}</span>
              </template>
            </ElTableColumn>
            <ElTableColumn label="存储(MB)" width="130">
              <template #default="{ row }">
                <ElInputNumber
                  v-if="isPlanEditing(row)"
                  v-model="planDraft!.storageQuotaMb"
                  :min="1"
                  :max="1048576"
                  controls-position="right"
                  class="w-full!"
                />
                <span v-else>{{ row.storageQuotaMb }}</span>
              </template>
            </ElTableColumn>
            <ElTableColumn label="状态" width="90" align="center">
              <template #default="{ row }">
                <ElTag size="small" :type="row.enabled ? 'success' : 'info'">
                  {{ row.enabled ? '上架' : '下架' }}
                </ElTag>
              </template>
            </ElTableColumn>
            <ElTableColumn label="操作" width="168" fixed="right">
              <template #default="{ row }">
                <template v-if="isPlanEditing(row)">
                  <ElButton link type="primary" :loading="acting" @click="savePlanRow">
                    保存
                  </ElButton>
                  <ElButton link :disabled="acting" @click="cancelPlanEdit">取消</ElButton>
                </template>
                <template v-else>
                  <ElButton link type="primary" :disabled="acting" @click="startPlanEdit(row)">
                    编辑
                  </ElButton>
                  <ElButton
                    link
                    :type="row.enabled ? 'danger' : 'primary'"
                    :disabled="row.planType === 'trial' || acting || !!planEditKey || !!packEditKey"
                    @click="togglePlanShelf(row)"
                  >
                    {{ row.enabled ? '下架' : '上架' }}
                  </ElButton>
                </template>
              </template>
            </ElTableColumn>
          </ElTable>
          <p class="mt-2 text-xs text-g-500">
            试用套餐价格固定为 0 且保持上架；保存后新单按新价结算。
          </p>
        </section>

        <section>
          <h3 class="text-sm font-medium text-g-800 mb-3">扩容包</h3>
          <ElTable
            v-loading="loading"
            :data="packs"
            class="w-full"
            :size="tableSize"
            :stripe="isZebra"
            :border="isBorder"
            :header-cell-style="headerCellStyle"
          >
            <ElTableColumn prop="id" label="ID" width="140" />
            <ElTableColumn prop="productType" label="类型" width="140" />
            <ElTableColumn label="名称" min-width="160">
              <template #default="{ row }">
                <ElInput v-if="isPackEditing(row)" v-model="packDraft!.name" maxlength="64" />
                <span v-else>{{ row.name }}</span>
              </template>
            </ElTableColumn>
            <ElTableColumn label="价格(元)" width="140">
              <template #default="{ row }">
                <ElInputNumber
                  v-if="isPackEditing(row)"
                  v-model="packDraft!.amount"
                  :min="0"
                  :max="999999"
                  controls-position="right"
                  class="w-full!"
                />
                <span v-else>{{ row.amount }}</span>
              </template>
            </ElTableColumn>
            <ElTableColumn label="人物+" width="120">
              <template #default="{ row }">
                <ElInputNumber
                  v-if="isPackEditing(row)"
                  v-model="packDraft!.personAdd"
                  :min="0"
                  :max="1000000"
                  controls-position="right"
                  class="w-full!"
                />
                <span v-else>{{ row.personAdd }}</span>
              </template>
            </ElTableColumn>
            <ElTableColumn label="存储+(MB)" width="130">
              <template #default="{ row }">
                <ElInputNumber
                  v-if="isPackEditing(row)"
                  v-model="packDraft!.storageAddMb"
                  :min="0"
                  :max="1048576"
                  controls-position="right"
                  class="w-full!"
                />
                <span v-else>{{ row.storageAddMb }}</span>
              </template>
            </ElTableColumn>
            <ElTableColumn label="状态" width="90" align="center">
              <template #default="{ row }">
                <ElTag size="small" :type="row.enabled ? 'success' : 'info'">
                  {{ row.enabled ? '上架' : '下架' }}
                </ElTag>
              </template>
            </ElTableColumn>
            <ElTableColumn label="操作" width="168" fixed="right">
              <template #default="{ row }">
                <template v-if="isPackEditing(row)">
                  <ElButton link type="primary" :loading="acting" @click="savePackRow">
                    保存
                  </ElButton>
                  <ElButton link :disabled="acting" @click="cancelPackEdit">取消</ElButton>
                </template>
                <template v-else>
                  <ElButton link type="primary" :disabled="acting" @click="startPackEdit(row)">
                    编辑
                  </ElButton>
                  <ElButton
                    link
                    :type="row.enabled ? 'danger' : 'primary'"
                    :disabled="acting || !!planEditKey || !!packEditKey"
                    @click="togglePackShelf(row)"
                  >
                    {{ row.enabled ? '下架' : '上架' }}
                  </ElButton>
                </template>
              </template>
            </ElTableColumn>
          </ElTable>
        </section>
      </div>
    </ElCard>
  </div>
</template>

<script setup lang="ts">
  import { ElMessage, ElMessageBox } from 'element-plus'
  import { storeToRefs } from 'pinia'
  import {
    fetchOpsCatalog,
    fetchOpsUpdateCatalog,
    type OpsCatalogPack,
    type OpsCatalogPlan
  } from '@/api/ops'
  import { useTableStore } from '@/store/modules/table'

  defineOptions({ name: 'OpsCatalog' })

  const tableStore = useTableStore()
  const { tableSize, isZebra, isBorder, isHeaderBackground } = storeToRefs(tableStore)
  const headerCellStyle = computed(() => ({
    background: isHeaderBackground.value
      ? 'var(--el-fill-color-lighter)'
      : 'var(--default-box-color)'
  }))

  const loading = ref(false)
  const acting = ref(false)
  const updatedAt = ref('')
  const plans = ref<OpsCatalogPlan[]>([])
  const packs = ref<OpsCatalogPack[]>([])

  /** 当前行内编辑：一次只编一行 */
  const planEditKey = ref<string | null>(null)
  const packEditKey = ref<string | null>(null)
  const planDraft = ref<OpsCatalogPlan | null>(null)
  const packDraft = ref<OpsCatalogPack | null>(null)

  const isPlanEditing = (row: OpsCatalogPlan) => planEditKey.value === row.planType
  const isPackEditing = (row: OpsCatalogPack) => packEditKey.value === row.id

  async function load() {
    if (planEditKey.value || packEditKey.value) {
      cancelPlanEdit()
      cancelPackEdit()
    }
    loading.value = true
    try {
      const res = await fetchOpsCatalog()
      plans.value = (res.plans || []).map((p) => ({ ...p }))
      packs.value = (res.packs || []).map((p) => ({ ...p }))
      updatedAt.value = res.updatedAt || ''
    } catch (e: unknown) {
      ElMessage.error(e instanceof Error ? e.message : '加载商品配置失败')
    } finally {
      loading.value = false
    }
  }

  function startPlanEdit(row: OpsCatalogPlan) {
    if (packEditKey.value) {
      ElMessage.warning('请先结束扩容包的编辑')
      return
    }
    if (planEditKey.value && planEditKey.value !== row.planType) {
      ElMessage.warning('请先保存或取消当前套餐编辑')
      return
    }
    planEditKey.value = row.planType
    planDraft.value = { ...row }
  }

  function cancelPlanEdit() {
    planEditKey.value = null
    planDraft.value = null
  }

  function startPackEdit(row: OpsCatalogPack) {
    if (planEditKey.value) {
      ElMessage.warning('请先结束年付套餐的编辑')
      return
    }
    if (packEditKey.value && packEditKey.value !== row.id) {
      ElMessage.warning('请先保存或取消当前扩容包编辑')
      return
    }
    packEditKey.value = row.id
    packDraft.value = { ...row }
  }

  function cancelPackEdit() {
    packEditKey.value = null
    packDraft.value = null
  }

  async function persist(nextPlans: OpsCatalogPlan[], nextPacks: OpsCatalogPack[], okMsg: string) {
    acting.value = true
    try {
      const res = await fetchOpsUpdateCatalog({
        plans: nextPlans.map((p) => ({
          planType: p.planType,
          name: p.name,
          price: p.price,
          enabled: p.enabled,
          durationDays: p.durationDays,
          personQuota: p.personQuota,
          storageQuotaMb: p.storageQuotaMb
        })),
        packs: nextPacks.map((p) => ({
          id: p.id,
          name: p.name,
          amount: p.amount,
          enabled: p.enabled,
          personAdd: p.personAdd,
          storageAddMb: p.storageAddMb
        }))
      })
      plans.value = (res.plans || []).map((p) => ({ ...p }))
      packs.value = (res.packs || []).map((p) => ({ ...p }))
      updatedAt.value = res.updatedAt || ''
      ElMessage.success(okMsg)
      return true
    } catch (e: unknown) {
      ElMessage.error(e instanceof Error ? e.message : '保存失败')
      return false
    } finally {
      acting.value = false
    }
  }

  async function savePlanRow() {
    if (!planDraft.value) return
    if (!planDraft.value.name?.trim()) {
      ElMessage.warning('请填写名称')
      return
    }
    if (planDraft.value.planType === 'trial') {
      planDraft.value.price = 0
      planDraft.value.enabled = true
    }
    const nextPlans = plans.value.map((p) =>
      p.planType === planDraft.value!.planType ? { ...planDraft.value! } : p
    )
    const ok = await persist(nextPlans, packs.value, '套餐已保存，前台与官网将按新价展示')
    if (ok) cancelPlanEdit()
  }

  async function savePackRow() {
    if (!packDraft.value) return
    if (!packDraft.value.name?.trim()) {
      ElMessage.warning('请填写名称')
      return
    }
    const nextPacks = packs.value.map((p) =>
      p.id === packDraft.value!.id ? { ...packDraft.value! } : p
    )
    const ok = await persist(plans.value, nextPacks, '扩容包已保存，前台与官网将按新价展示')
    if (ok) cancelPackEdit()
  }

  async function togglePlanShelf(row: OpsCatalogPlan) {
    if (row.planType === 'trial') return
    const nextEnabled = !row.enabled
    try {
      await ElMessageBox.confirm(
        `确认将「${row.name}」${nextEnabled ? '上架' : '下架'}？`,
        '上下架确认',
        { type: 'warning', confirmButtonText: '确认', cancelButtonText: '取消' }
      )
    } catch {
      return
    }
    const nextPlans = plans.value.map((p) =>
      p.planType === row.planType ? { ...p, enabled: nextEnabled } : p
    )
    await persist(nextPlans, packs.value, nextEnabled ? '已上架' : '已下架')
  }

  async function togglePackShelf(row: OpsCatalogPack) {
    const nextEnabled = !row.enabled
    try {
      await ElMessageBox.confirm(
        `确认将「${row.name}」${nextEnabled ? '上架' : '下架'}？`,
        '上下架确认',
        { type: 'warning', confirmButtonText: '确认', cancelButtonText: '取消' }
      )
    } catch {
      return
    }
    const nextPacks = packs.value.map((p) => (p.id === row.id ? { ...p, enabled: nextEnabled } : p))
    await persist(plans.value, nextPacks, nextEnabled ? '已上架' : '已下架')
  }

  onMounted(load)
</script>
