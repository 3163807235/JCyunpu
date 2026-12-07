<!-- 个人中心 · 认领谱中的自己 · 本人认领专题 v0.1.2 §7 -->
<template>
  <ElDialog
    :model-value="visible"
    :title="`认领 · ${genealogyName}`"
    width="560px"
    align-center
    destroy-on-close
    @update:model-value="emit('update:visible', $event)"
    @closed="reset"
  >
    <p class="text-xs text-g-500 mb-3">
      输入名讳查找已录入的在世人物。提交后由修谱委员会确认，通过后才能在人员列表里维护自己的资料。
    </p>
    <div class="mb-3 flex gap-2">
      <ElInput
        v-model="keyword"
        clearable
        placeholder="输入名讳"
        @keyup.enter="onSearch"
      />
      <ElButton type="primary" :loading="searching" v-ripple @click="onSearch">查找</ElButton>
    </div>
    <ElTable :data="candidates" stripe border empty-text="请先输入名讳查找">
      <ElTableColumn prop="nameWei" label="名讳" min-width="120" />
      <ElTableColumn label="世代" width="90">
        <template #default="{ row }">{{ row.generation ? `第${row.generation}世` : '—' }}</template>
      </ElTableColumn>
      <ElTableColumn label="性别" width="80">
        <template #default="{ row }">{{ row.gender === 1 ? '男' : row.gender === 2 ? '女' : '未知' }}</template>
      </ElTableColumn>
      <ElTableColumn label="操作" width="110" fixed="right">
        <template #default="{ row }">
          <ElButton link type="primary" @click="onClaim(row)">申请认领</ElButton>
        </template>
      </ElTableColumn>
    </ElTable>
  </ElDialog>
</template>

<script setup lang="ts">
  import { ElMessage } from 'element-plus'
  import { fetchSelfProfileCandidates, submitSelfClaim } from '@/api/self-profile'

  defineOptions({ name: 'SelfClaimDialog' })

  const props = defineProps<{
    visible: boolean
    genealogyId: number
    genealogyName: string
  }>()

  const emit = defineEmits<{
    'update:visible': [boolean]
    success: []
  }>()

  const keyword = ref('')
  const searching = ref(false)
  const candidates = ref<Api.SelfProfile.Candidate[]>([])

  const reset = () => {
    keyword.value = ''
    candidates.value = []
  }

  const onSearch = async () => {
    if (!keyword.value.trim()) {
      ElMessage.warning('请输入名讳后再查找')
      return
    }
    searching.value = true
    try {
      candidates.value = await fetchSelfProfileCandidates(props.genealogyId, keyword.value.trim())
    } finally {
      searching.value = false
    }
  }

  const onClaim = async (row: Api.SelfProfile.Candidate) => {
    await submitSelfClaim(props.genealogyId, row.id)
    ElMessage.success('已提交认领，请等待委员会确认')
    emit('update:visible', false)
    emit('success')
  }
</script>
