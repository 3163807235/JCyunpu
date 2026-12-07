<!-- 人员列表 · 委员会确认认领与本人资料 · 认领专题 v0.1.2 §7 -->
<template>
  <ElDialog
    :model-value="visible"
    title="认领与资料确认"
    width="860px"
    align-center
    destroy-on-close
    @update:model-value="emit('update:visible', $event)"
    @open="load"
  >
    <div v-loading="loading">
      <div class="mb-3 text-sm text-g-600">待确认认领</div>
      <ElTable :data="claims" stripe border>
        <ElTableColumn prop="userLabel" label="申请人" min-width="120" />
        <ElTableColumn prop="personName" label="人物" min-width="120" />
        <ElTableColumn label="世代" width="90">
          <template #default="{ row }">{{ row.generation ? `第${row.generation}世` : '—' }}</template>
        </ElTableColumn>
        <ElTableColumn prop="note" label="说明" min-width="140" show-overflow-tooltip />
        <ElTableColumn label="操作" width="140" fixed="right">
          <template #default="{ row }">
            <ElButton link type="primary" @click="onApproveClaim(row)">通过</ElButton>
            <ElButton link type="danger" @click="onRejectClaim(row)">驳回</ElButton>
          </template>
        </ElTableColumn>
      </ElTable>

      <div class="mt-6 mb-3 text-sm text-g-600">待确认资料</div>
      <ElTable :data="changes" stripe border>
        <ElTableColumn prop="userLabel" label="申请人" min-width="110" />
        <ElTableColumn prop="personName" label="原名讳" min-width="100" />
        <ElTableColumn prop="nameWei" label="申请名讳" min-width="100" />
        <ElTableColumn label="性别" width="70">
          <template #default="{ row }">{{ genderLabel(row.gender) }}</template>
        </ElTableColumn>
        <ElTableColumn prop="birthDate" label="生" min-width="120" show-overflow-tooltip />
        <ElTableColumn prop="nativePlace" label="籍贯" min-width="120" show-overflow-tooltip />
        <ElTableColumn label="操作" width="140" fixed="right">
          <template #default="{ row }">
            <ElButton link type="primary" @click="onApproveChange(row)">通过</ElButton>
            <ElButton link type="danger" @click="onRejectChange(row)">驳回</ElButton>
          </template>
        </ElTableColumn>
      </ElTable>
    </div>
  </ElDialog>
</template>

<script setup lang="ts">
  import { ElMessage } from 'element-plus'
  import {
    approveSelfChange,
    approveSelfClaim,
    fetchPendingChanges,
    fetchPendingClaims,
    rejectSelfChange,
    rejectSelfClaim
  } from '@/api/self-profile'

  defineOptions({ name: 'SelfProfileReviewDialog' })

  const props = defineProps<{
    visible: boolean
    genealogyId: number
  }>()

  const emit = defineEmits<{
    'update:visible': [boolean]
    changed: []
  }>()

  const loading = ref(false)
  const claims = ref<Api.SelfProfile.ClaimItem[]>([])
  const changes = ref<Api.SelfProfile.ChangeItem[]>([])

  const genderLabel = (gender?: number) => (gender === 1 ? '男' : gender === 2 ? '女' : '未知')

  const load = async () => {
    if (!props.genealogyId) return
    loading.value = true
    try {
      const [claimRows, changeRows] = await Promise.all([
        fetchPendingClaims(props.genealogyId),
        fetchPendingChanges(props.genealogyId)
      ])
      claims.value = claimRows
      changes.value = changeRows
    } finally {
      loading.value = false
    }
  }

  const onApproveClaim = async (row: Api.SelfProfile.ClaimItem) => {
    await approveSelfClaim(props.genealogyId, row.id)
    ElMessage.success('已通过认领')
    await load()
    emit('changed')
  }

  const onRejectClaim = async (row: Api.SelfProfile.ClaimItem) => {
    await rejectSelfClaim(props.genealogyId, row.id)
    ElMessage.success('已驳回')
    await load()
    emit('changed')
  }

  const onApproveChange = async (row: Api.SelfProfile.ChangeItem) => {
    await approveSelfChange(props.genealogyId, row.id)
    ElMessage.success('已写入人物资料')
    await load()
    emit('changed')
  }

  const onRejectChange = async (row: Api.SelfProfile.ChangeItem) => {
    await rejectSelfChange(props.genealogyId, row.id)
    ElMessage.success('已驳回')
    await load()
    emit('changed')
  }
</script>
