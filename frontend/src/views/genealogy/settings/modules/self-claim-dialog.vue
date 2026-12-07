<!-- 个人中心 · 认领谱中已录入的自己 · 认领专题 v0.1.2 §7 -->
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
      输入名讳查找在世、尚未被认领的人物。提交后由修谱委员会确认，通过前不能改资料。
    </p>
    <div class="mb-3 flex flex-wrap items-center gap-2">
      <ElInput
        v-model="keyword"
        class="!w-64"
        clearable
        placeholder="输入名讳查找"
        @keyup.enter="onSearch"
      />
      <ElButton type="primary" :loading="searching" v-ripple @click="onSearch">查找</ElButton>
    </div>
    <ElTable :data="candidates" stripe border>
      <ElTableColumn prop="nameWei" label="名讳" min-width="120" />
      <ElTableColumn label="世代" width="90">
        <template #default="{ row }">第{{ row.generation }}世</template>
      </ElTableColumn>
      <ElTableColumn label="性别" width="80">
        <template #default="{ row }">{{ genderLabel(row.gender) }}</template>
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

  const genderLabel = (gender: number) => (gender === 1 ? '男' : gender === 2 ? '女' : '未知')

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
