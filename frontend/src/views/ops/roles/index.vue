<!-- 角色权限 · §2.3 页面 06 Tab2 / v3.1.11 -->
<template>
  <div class="ops-roles art-full-height art-page-view">
    <ElCard shadow="never" class="art-table-card !mt-0">
      <ArtTableHeader v-model:columns="columnChecks" :loading="loading" @refresh="load" />
      <ArtTable :loading="loading" :data="roles" :columns="columns" />
    </ElCard>

    <ElDialog
      v-model="visible"
      :title="`${current?.name || ''} · 权限`"
      width="640px"
      align-center
      destroy-on-close
    >
      <ElCheckboxGroup v-model="checked" :disabled="!canSave">
        <div v-for="group in OPS_PERMISSION_GROUPS" :key="group.title" class="mb-4">
          <p class="mb-2 text-sm font-medium text-g-700">{{ group.title }}</p>
          <div class="grid grid-cols-1 sm:grid-cols-2 gap-2 pl-1">
            <ElCheckbox v-for="code in group.codes" :key="code" :value="code" class="!mr-0">
              {{ opsPermissionLabel(code) }}
            </ElCheckbox>
          </div>
        </div>
      </ElCheckboxGroup>
      <template #footer>
        <ElButton @click="visible = false">关闭</ElButton>
        <ElButton v-if="canSave" type="primary" :loading="saving" v-ripple @click="save">
          保存
        </ElButton>
      </template>
    </ElDialog>
  </div>
</template>

<script setup lang="ts">
  import { ElButton, ElMessage } from 'element-plus'
  import {
    fetchOpsRoles,
    fetchOpsUpdateRolePermissions,
    type OpsRoleItem
  } from '@/api/ops'
  import { useTableColumns } from '@/hooks/core/useTableColumns'
  import {
    hasOpsPermission,
    OPS_PERMISSION_GROUPS,
    opsPermissionLabel
  } from '@/utils/ops-permission'

  defineOptions({ name: 'OpsRoles' })

  const canEdit = computed(() => hasOpsPermission('ops:roles:edit'))
  const loading = ref(false)
  const saving = ref(false)
  const roles = ref<OpsRoleItem[]>([])
  const visible = ref(false)
  const current = ref<OpsRoleItem | null>(null)
  const checked = ref<string[]>([])

  const canSave = computed(() => !!current.value?.editable && canEdit.value)

  const { columns, columnChecks } = useTableColumns<OpsRoleItem>(() => [
    { prop: 'roleCode', label: '角色码', width: 160, formatter: (r) => r.roleCode },
    { prop: 'name', label: '名称', width: 140, formatter: (r) => r.name },
    {
      prop: 'description',
      label: '说明',
      minWidth: 200,
      formatter: (r) => r.description || '—'
    },
    {
      prop: 'permCount',
      label: '权限数',
      width: 90,
      formatter: (r) => r.permissions?.length || 0
    },
    {
      prop: 'ops',
      label: '操作',
      width: 120,
      fixed: 'right' as const,
      disabled: true,
      formatter: (r) =>
        h(
          ElButton,
          { link: true, type: 'primary', onClick: () => openEdit(r) },
          () => (r.editable && canEdit.value ? '配置' : '查看')
        )
    }
  ])

  async function load() {
    loading.value = true
    try {
      roles.value = (await fetchOpsRoles()) || []
    } catch (e: unknown) {
      ElMessage.error(e instanceof Error ? e.message : '加载失败')
    } finally {
      loading.value = false
    }
  }

  function openEdit(row: OpsRoleItem) {
    current.value = row
    checked.value = [...(row.permissions || [])]
    visible.value = true
  }

  async function save() {
    if (!current.value) return
    saving.value = true
    try {
      const updated = await fetchOpsUpdateRolePermissions(current.value.roleCode, checked.value)
      ElMessage.success('角色权限已保存')
      visible.value = false
      await load()
      if (updated) {
        ElMessage.info('若变更影响当前账号，请重新登录以刷新权限')
      }
    } catch (e: unknown) {
      ElMessage.error(e instanceof Error ? e.message : '保存失败')
    } finally {
      saving.value = false
    }
  }

  onMounted(load)
</script>
