<!-- 人员列表 · 编辑自己这条人物 · 认领专题 v0.1.2 §4 / §7 -->
<template>
  <ElDialog
    :model-value="visible"
    title="编辑我的资料"
    width="720px"
    align-center
    destroy-on-close
    @update:model-value="emit('update:visible', $event)"
    @open="load"
  >
    <div v-loading="loading">
      <ElAlert class="mb-4!" :closable="false" :type="mode === 'revision' ? 'warning' : 'success'" :title="modeTitle" />
      <p v-if="generation" class="mb-3 text-sm text-g-500">
        第{{ generation }}世。世代和亲属关系由修谱委员会维护。
      </p>
      <ElForm label-position="top">
        <div class="grid grid-cols-1 gap-x-4 md:grid-cols-2">
          <ElFormItem label="名讳">
            <ElInput v-model="form.nameWei" maxlength="32" clearable />
          </ElFormItem>
          <ElFormItem label="性别">
            <ElSelect v-model="form.gender" class="w-full">
              <ElOption :value="1" label="男" />
              <ElOption :value="2" label="女" />
              <ElOption :value="0" label="未知" />
            </ElSelect>
          </ElFormItem>
          <ElFormItem label="字">
            <ElInput v-model="form.nameZi" maxlength="32" clearable />
          </ElFormItem>
          <ElFormItem label="号">
            <ElInput v-model="form.nameHao" maxlength="64" clearable />
          </ElFormItem>
          <ElFormItem label="排行">
            <ElInput v-model="form.xingdi" maxlength="32" clearable />
          </ElFormItem>
          <ElFormItem label="字辈">
            <ElInput v-model="form.zibei" maxlength="16" clearable />
          </ElFormItem>
          <ElFormItem label="在世">
            <ElSelect v-model="form.isAlive" class="w-full">
              <ElOption :value="1" label="在世" />
              <ElOption :value="0" label="已故" />
            </ElSelect>
          </ElFormItem>
          <ElFormItem label="生">
            <ElInput v-model="form.birthDate" maxlength="32" clearable />
          </ElFormItem>
          <ElFormItem label="卒">
            <ElInput v-model="form.deathDate" maxlength="32" clearable />
          </ElFormItem>
          <ElFormItem label="籍贯 / 出生地">
            <ElInput v-model="form.nativePlace" maxlength="128" clearable />
          </ElFormItem>
          <ElFormItem label="卒地 / 墓葬" class="md:col-span-2">
            <ElInput v-model="form.burialPlace" maxlength="256" clearable />
          </ElFormItem>
        </div>
        <ElFormItem label="传记">
          <ElInput v-model="form.biography" type="textarea" :rows="4" maxlength="4000" show-word-limit />
        </ElFormItem>
      </ElForm>
    </div>
    <template #footer>
      <ElButton @click="emit('update:visible', false)">取消</ElButton>
      <ElButton type="primary" :loading="saving" v-ripple @click="onSave">
        {{ mode === 'revision' ? '提交委员会确认' : '保存' }}
      </ElButton>
    </template>
  </ElDialog>
</template>

<script setup lang="ts">
  import { ElMessage } from 'element-plus'
  import { fetchSelfProfile, saveSelfProfile } from '@/api/self-profile'

  defineOptions({ name: 'SelfProfileEditDialog' })

  const props = defineProps<{
    visible: boolean
    genealogyId: number
  }>()

  const emit = defineEmits<{
    'update:visible': [boolean]
    saved: []
  }>()

  const loading = ref(false)
  const saving = ref(false)
  const mode = ref<Api.SelfProfile.Mode>('maintenance')
  const generation = ref<number | undefined>()
  const form = reactive<Api.SelfProfile.UpdateParams>({
    nameWei: '',
    nameZi: '',
    nameHao: '',
    gender: 0,
    xingdi: '',
    zibei: '',
    isAlive: 1,
    birthDate: '',
    deathDate: '',
    nativePlace: '',
    burialPlace: '',
    biography: ''
  })

  const modeTitle = computed(() =>
    mode.value === 'revision'
      ? '本期修谱尚未归档。提交后由委员会确认才写入。'
      : '当前没有进行中的修谱项目。保存后直接写入你自己的人物资料。'
  )

  const load = async () => {
    if (!props.genealogyId) return
    loading.value = true
    try {
      const profile = await fetchSelfProfile(props.genealogyId)
      mode.value = profile.mode
      const person = profile.person
      const pending = profile.pendingChange
      generation.value = person?.generation
      form.nameWei = pending?.nameWei ?? person?.nameWei ?? ''
      form.nameZi = pending?.nameZi ?? person?.nameZi ?? ''
      form.nameHao = pending?.nameHao ?? person?.nameHao ?? ''
      form.gender = pending?.gender ?? person?.gender ?? 0
      form.xingdi = pending?.xingdi ?? person?.xingdi ?? ''
      form.zibei = pending?.zibei ?? person?.zibei ?? ''
      form.isAlive = pending?.isAlive ?? person?.isAlive ?? 1
      form.birthDate = pending?.birthDate ?? person?.birthDate ?? ''
      form.deathDate = pending?.deathDate ?? person?.deathDate ?? ''
      form.nativePlace = pending?.nativePlace ?? person?.nativePlace ?? ''
      form.burialPlace = pending?.burialPlace ?? person?.burialPlace ?? ''
      form.biography = pending?.biography ?? person?.biography ?? ''
    } finally {
      loading.value = false
    }
  }

  const onSave = async () => {
    saving.value = true
    try {
      const result = await saveSelfProfile(props.genealogyId, { ...form })
      ElMessage.success(result.applied ? '已保存' : '已提交，等待委员会确认')
      emit('update:visible', false)
      emit('saved')
    } finally {
      saving.value = false
    }
  }
</script>
