<!-- 更改/向上添加生父 · 产品 §3.4：禁环路；顶端可新建父亲 -->
<template>
  <ElDialog
    :model-value="visible"
    :title="dialogTitle"
    width="520px"
    align-center
    destroy-on-close
    @close="emit('update:visible', false)"
  >
    <p v-if="person" class="text-sm text-g-600 mb-2">
      成员：{{ person.nameWei }}（{{ person.personNo }} · 第{{ person.generation }}世）
    </p>
    <p class="text-xs text-g-500 mb-4">{{ tipText }}</p>

    <ElRadioGroup v-if="isApex" v-model="mode" class="mb-4">
      <ElRadioButton value="existing">选择已有人物</ElRadioButton>
      <ElRadioButton value="create">向上新建父亲</ElRadioButton>
    </ElRadioGroup>

    <ElForm v-if="mode === 'existing'" label-position="top">
      <ElFormItem label="新的生父" required>
        <ElSelect v-model="fatherId" filterable clearable class="w-full" placeholder="选择生父">
          <ElOption
            v-for="p in candidates"
            :key="p.id"
            :label="`${p.nameWei}（${p.personNo} · 第${p.generation}世）`"
            :value="p.id"
          />
        </ElSelect>
      </ElFormItem>
    </ElForm>

    <ElForm v-else label-position="top">
      <div class="grid grid-cols-1 gap-x-3 md:grid-cols-2">
        <ElFormItem label="名讳" required>
          <ElInput v-model="createForm.nameWei" maxlength="32" clearable />
        </ElFormItem>
        <ElFormItem label="性别">
          <ElSelect v-model="createForm.gender" class="w-full">
            <ElOption :value="1" label="男" />
            <ElOption :value="0" label="未知" />
          </ElSelect>
        </ElFormItem>
        <ElFormItem label="字">
          <ElInput v-model="createForm.nameZi" maxlength="32" clearable />
        </ElFormItem>
        <ElFormItem label="号">
          <ElInput v-model="createForm.nameHao" maxlength="64" clearable />
        </ElFormItem>
        <ElFormItem label="在世">
          <ElSelect v-model="createForm.isAlive" class="w-full">
            <ElOption :value="0" label="已故" />
            <ElOption :value="1" label="在世" />
          </ElSelect>
        </ElFormItem>
        <ElFormItem label="生">
          <ElInput v-model="createForm.birthDate" maxlength="32" clearable />
        </ElFormItem>
      </div>
      <p class="text-xs text-g-500">
        保存后将挂为当前人物的生父。若当前是第 1 世，本人及子孙世代会各加 1，新父为第 1 世。
      </p>
    </ElForm>

    <template #footer>
      <ElButton @click="emit('update:visible', false)">取消</ElButton>
      <ElButton type="primary" :loading="submitting" @click="submit">保存</ElButton>
    </template>
  </ElDialog>
</template>

<script setup lang="ts">
  import { ElMessage } from 'element-plus'
  import { fetchAddFatherAbove } from '@/api/person'
  import { fetchSetFather } from '@/api/relationship'
  import { canBeFatherOf, isLineageApex } from '@/utils/genealogy/person-descendants'

  defineOptions({ name: 'PersonFatherDialog' })

  const props = defineProps<{
    visible: boolean
    genealogyId: number
    person: Api.Person.Item | null
    persons: Api.Person.Item[]
    /** 当前人物的生父关系（可多条，一般一条） */
    fatherRelations: Api.Relationship.Item[]
    relations: Api.Relationship.Item[]
  }>()

  const emit = defineEmits<{
    'update:visible': [boolean]
    success: []
  }>()

  type Mode = 'existing' | 'create'
  const mode = ref<Mode>('existing')
  const fatherId = ref<number>()
  const submitting = ref(false)
  const createForm = reactive({
    nameWei: '',
    nameZi: '',
    nameHao: '',
    gender: 1 as 0 | 1,
    isAlive: 0 as 0 | 1,
    birthDate: ''
  })

  const isApex = computed(() =>
    props.person ? isLineageApex(props.person.id, props.relations) : false
  )

  const dialogTitle = computed(() =>
    isApex.value && mode.value === 'create' ? '向上添加父亲' : '更改父节点'
  )

  const tipText = computed(() => {
    if (mode.value === 'create') {
      return '仅结构树最顶端人物可向上新建父亲，用于补录始祖之上的父辈。'
    }
    const current = currentFatherName.value || '未设置'
    return `当前生父：${current}。不可选择本人或其子孙。保存后替换「生父」关系（嗣父等其他父系关系一并替换为生父）。`
  })

  const candidates = computed(() => {
    if (!props.person) return []
    return props.persons.filter(
      (p) =>
        p.gender !== 2 &&
        canBeFatherOf(props.person!.id, p.id, props.relations)
    )
  })

  const currentFatherName = computed(() => {
    const rel = props.fatherRelations[0]
    if (!rel) return ''
    const p = props.persons.find((x) => x.id === rel.toPersonId)
    return p?.nameWei || `#${rel.toPersonId}`
  })

  watch(
    () => props.visible,
    (v) => {
      if (!v) return
      fatherId.value = props.fatherRelations[0]?.toPersonId
      mode.value = isApex.value && !props.fatherRelations.length ? 'create' : 'existing'
      createForm.nameWei = ''
      createForm.nameZi = ''
      createForm.nameHao = ''
      createForm.gender = 1
      createForm.isAlive = 0
      createForm.birthDate = ''
    }
  )

  const submit = async () => {
    if (!props.person) return
    if (mode.value === 'create') {
      if (!createForm.nameWei.trim()) {
        ElMessage.warning('请填写父亲名讳')
        return
      }
    } else {
      if (!fatherId.value) {
        ElMessage.warning('请选择生父')
        return
      }
      if (!canBeFatherOf(props.person.id, fatherId.value, props.relations)) {
        ElMessage.warning('不能将子孙设为父亲')
        return
      }
      if (props.fatherRelations.some((r) => r.toPersonId === fatherId.value)) {
        ElMessage.info('生父未变更')
        emit('update:visible', false)
        return
      }
    }
    submitting.value = true
    try {
      if (mode.value === 'create') {
        await fetchAddFatherAbove(props.genealogyId, props.person.id, {
          nameWei: createForm.nameWei.trim(),
          nameZi: createForm.nameZi.trim() || undefined,
          nameHao: createForm.nameHao.trim() || undefined,
          gender: createForm.gender,
          generation: Math.max(1, (props.person.generation || 1) - 1),
          isAlive: createForm.isAlive,
          birthDate: createForm.birthDate.trim() || undefined,
          privacyLevel: 1
        })
        ElMessage.success('已向上添加父亲')
      } else {
        await fetchSetFather(
          props.genealogyId,
          props.person.id,
          fatherId.value!,
          '列表更改父节点'
        )
        ElMessage.success('已更新生父')
      }
      emit('success')
      emit('update:visible', false)
    } catch (e: any) {
      ElMessage.error(e?.message || '更新失败')
    } finally {
      submitting.value = false
    }
  }
</script>
