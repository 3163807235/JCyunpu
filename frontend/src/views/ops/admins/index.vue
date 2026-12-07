<!-- 管理员管理 · §2.3 页面 06 Tab1 / v3.1.11 -->
<template>
  <div class="ops-admins art-full-height art-page-view">
    <ElCard shadow="never" class="art-table-card !mt-0">
      <ArtTableHeader v-model:columns="columnChecks" :loading="loading" @refresh="load">
        <template #left>
          <ElSpace wrap>
            <ElButton v-if="canEdit" type="primary" v-ripple @click="openGrant">授予角色</ElButton>
          </ElSpace>
        </template>
      </ArtTableHeader>
      <ArtTable :loading="loading" :data="rows" :columns="columns" />
    </ElCard>

    <ElDialog
      v-model="grantVisible"
      :title="editing ? '编辑运营角色' : '授予运营角色'"
      width="480px"
      align-center
      destroy-on-close
    >
      <ElForm label-width="88px">
        <ElFormItem v-if="!editing" label="手机号">
          <ElInput v-model="grantForm.phone" placeholder="已注册用户手机号" maxlength="20" />
        </ElFormItem>
        <ElFormItem v-else label="账号">
          <span>{{ editing.nickName }}（{{ editing.phone }}）</span>
        </ElFormItem>
        <ElFormItem label="运营角色">
          <ElCheckboxGroup v-model="grantForm.roles">
            <ElCheckbox v-for="r in roleOptions" :key="r.roleCode" :value="r.roleCode">
              {{ r.name }}
            </ElCheckbox>
          </ElCheckboxGroup>
        </ElFormItem>
      </ElForm>
      <template #footer>
        <ElButton @click="grantVisible = false">取消</ElButton>
        <ElButton type="primary" :loading="saving" v-ripple @click="saveGrant">保存</ElButton>
      </template>
    </ElDialog>
  </div>
</template>

<script setup lang="ts">
  import { ElButton, ElMessage, ElMessageBox, ElTag } from 'element-plus'
  import {
    fetchOpsAdmins,
    fetchOpsGrantAdmin,
    fetchOpsRevokeAdmin,
    fetchOpsRoles,
    fetchOpsUpdateAdmin,
    type OpsAdminItem,
    type OpsRoleItem
  } from '@/api/ops'
  import { useTableColumns } from '@/hooks/core/useTableColumns'
  import { hasOpsPermission } from '@/utils/ops-permission'

  defineOptions({ name: 'OpsAdmins' })

  const canEdit = computed(() => hasOpsPermission('ops:admins:edit'))
  const loading = ref(false)
  const saving = ref(false)
  const rows = ref<OpsAdminItem[]>([])
  const roleOptions = ref<OpsRoleItem[]>([])
  const grantVisible = ref(false)
  const editing = ref<OpsAdminItem | null>(null)
  const grantForm = reactive({ phone: '', roles: [] as string[] })

  function roleLabel(code: string) {
    return roleOptions.value.find((r) => r.roleCode === code)?.name || code
  }

  const { columns, columnChecks } = useTableColumns<OpsAdminItem>(() => {
    const cols = [
      { prop: 'id', label: 'ID', width: 80, formatter: (r: OpsAdminItem) => r.id },
      {
        prop: 'nickName',
        label: '昵称',
        minWidth: 120,
        formatter: (r: OpsAdminItem) => r.nickName
      },
      {
        prop: 'phone',
        label: '手机号',
        width: 140,
        formatter: (r: OpsAdminItem) => r.phone
      },
      {
        prop: 'roles',
        label: '角色',
        minWidth: 220,
        formatter: (r: OpsAdminItem) =>
          h(
            'div',
            { class: 'flex flex-wrap gap-1' },
            (r.roles || []).map((code) =>
              h(ElTag, { size: 'small', key: code }, () => roleLabel(code))
            )
          )
      },
      {
        prop: 'status',
        label: '状态',
        width: 90,
        formatter: (r: OpsAdminItem) =>
          h(
            ElTag,
            { size: 'small', type: r.status === 1 ? 'success' : 'danger' },
            () => (r.status === 1 ? '正常' : '禁用')
          )
      },
      {
        prop: 'lastLoginAt',
        label: '最近登录',
        width: 178,
        formatter: (r: OpsAdminItem) =>
          h('span', { class: 'whitespace-nowrap' }, r.lastLoginAt || '—')
      }
    ]
    if (canEdit.value) {
      cols.push({
        prop: 'ops',
        label: '操作',
        width: 220,
        fixed: 'right' as const,
        disabled: true,
        formatter: (r: OpsAdminItem) =>
          h('div', { class: 'flex items-center gap-1 flex-wrap' }, [
            h(ElButton, { link: true, type: 'primary', onClick: () => openEdit(r) }, () => '编辑'),
            h(
              ElButton,
              {
                link: true,
                type: 'warning',
                disabled: r.status !== 1,
                onClick: () => setStatus(r, 2)
              },
              () => '禁用'
            ),
            h(
              ElButton,
              {
                link: true,
                type: 'success',
                disabled: r.status === 1,
                onClick: () => setStatus(r, 1)
              },
              () => '启用'
            ),
            h(ElButton, { link: true, type: 'danger', onClick: () => onRevoke(r) }, () => '收回')
          ])
      } as any)
    }
    return cols
  })

  async function load() {
    loading.value = true
    try {
      const [admins, roles] = await Promise.all([fetchOpsAdmins(), fetchOpsRoles()])
      rows.value = admins || []
      roleOptions.value = roles || []
    } catch (e: unknown) {
      ElMessage.error(e instanceof Error ? e.message : '加载失败')
    } finally {
      loading.value = false
    }
  }

  function openGrant() {
    editing.value = null
    grantForm.phone = ''
    grantForm.roles = ['R_CS']
    grantVisible.value = true
  }

  function openEdit(row: OpsAdminItem) {
    editing.value = row
    grantForm.phone = ''
    grantForm.roles = [...row.roles]
    grantVisible.value = true
  }

  async function saveGrant() {
    if (!grantForm.roles.length) {
      ElMessage.warning('请至少选择一个运营角色')
      return
    }
    saving.value = true
    try {
      if (editing.value) {
        await fetchOpsUpdateAdmin(editing.value.id, { roles: grantForm.roles })
        ElMessage.success('已更新角色')
      } else {
        if (!grantForm.phone.trim()) {
          ElMessage.warning('请填写手机号')
          return
        }
        await fetchOpsGrantAdmin(grantForm.phone.trim(), grantForm.roles)
        ElMessage.success('已授予运营角色')
      }
      grantVisible.value = false
      await load()
    } catch (e: unknown) {
      ElMessage.error(e instanceof Error ? e.message : '保存失败')
    } finally {
      saving.value = false
    }
  }

  async function setStatus(row: OpsAdminItem, status: number) {
    try {
      await fetchOpsUpdateAdmin(row.id, { status })
      ElMessage.success(status === 1 ? '已启用' : '已禁用')
      await load()
    } catch (e: unknown) {
      ElMessage.error(e instanceof Error ? e.message : '操作失败')
    }
  }

  async function onRevoke(row: OpsAdminItem) {
    try {
      await ElMessageBox.confirm(`确认收回「${row.nickName}」的全部运营角色？`, '收回运营权限', {
        type: 'warning'
      })
      await fetchOpsRevokeAdmin(row.id)
      ElMessage.success('已收回')
      await load()
    } catch (e: unknown) {
      if (e !== 'cancel') ElMessage.error(e instanceof Error ? e.message : '操作失败')
    }
  }

  onMounted(load)
</script>
