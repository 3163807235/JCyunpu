<!-- 用户账号列表 · §2.3 后台页面 02 · 禁删；冻结/解冻/备注/导出 -->
<template>
  <div class="ops-users art-full-height art-page-view">
    <ArtSearchBar v-model="searchForm" :items="searchItems" @search="onSearch" @reset="onReset" />

    <ElCard class="art-table-card mt-3" shadow="never">
      <ArtTableHeader v-model:columns="columnChecks" :loading="loading" @refresh="load">
        <template #left>
          <ElSpace wrap>
            <ElButton v-ripple @click="onExport">
              <ArtSvgIcon icon="ri:download-2-line" class="mr-1 text-base" />
              导出
            </ElButton>
          </ElSpace>
        </template>
      </ArtTableHeader>
      <ArtTable
        :loading="loading"
        :data="records"
        :columns="columns"
        :pagination="pagination"
        @pagination:size-change="onSizeChange"
        @pagination:current-change="onPageChange"
      />
    </ElCard>

    <ElDialog
      v-model="detailVisible"
      title="用户详情"
      width="560px"
      align-center
      destroy-on-close
      class="ops-user-detail-dialog"
    >
      <template v-if="detail">
        <ElDescriptions :column="1" border>
          <ElDescriptionsItem label="账号ID">{{ detail.id }}</ElDescriptionsItem>
          <ElDescriptionsItem label="昵称">{{ detail.nickName }}</ElDescriptionsItem>
          <ElDescriptionsItem label="邮箱">{{ detail.email || '—' }}</ElDescriptionsItem>
          <ElDescriptionsItem label="手机号">{{ detail.phone }}</ElDescriptionsItem>
          <ElDescriptionsItem label="注册时间">{{ detail.registeredAt || '—' }}</ElDescriptionsItem>
          <ElDescriptionsItem label="套餐">{{ detail.planName }}</ElDescriptionsItem>
          <ElDescriptionsItem label="到期">{{ detail.expireAt || '—' }}</ElDescriptionsItem>
          <ElDescriptionsItem label="人物额度">
            {{ detail.personUsed }}/{{ detail.personLimit }}
          </ElDescriptionsItem>
          <ElDescriptionsItem label="存储(MB)">
            {{ detail.storageUsedMb }}/{{ detail.storageLimitMb }}
          </ElDescriptionsItem>
          <ElDescriptionsItem label="状态">
            {{ detail.status === 'frozen' ? '冻结' : '正常' }}
          </ElDescriptionsItem>
          <ElDescriptionsItem v-if="detail.freezeReason" label="冻结原因">
            {{ detail.freezeReason }}
          </ElDescriptionsItem>
        </ElDescriptions>
        <ElForm class="mt-4" label-position="top">
          <ElFormItem label="运营备注">
            <ElInput
              v-model="remarkDraft"
              type="textarea"
              :rows="3"
              maxlength="512"
              show-word-limit
              placeholder="跟进说明，写入审计"
            />
          </ElFormItem>
        </ElForm>
      </template>
      <template #footer>
        <ElButton @click="detailVisible = false">关闭</ElButton>
        <ElButton type="primary" :loading="acting" v-ripple @click="saveRemark">保存备注</ElButton>
      </template>
    </ElDialog>

    <ElDialog v-model="freezeVisible" title="冻结账号" width="440px" align-center destroy-on-close>
      <ElForm label-position="top">
        <ElFormItem label="冻结原因" required>
          <ElInput
            v-model="freezeReason"
            type="textarea"
            :rows="3"
            maxlength="200"
            show-word-limit
            placeholder="将写入审计日志"
          />
        </ElFormItem>
      </ElForm>
      <template #footer>
        <ElButton @click="freezeVisible = false">取消</ElButton>
        <ElButton type="danger" :loading="acting" v-ripple @click="confirmFreeze"
          >确认冻结</ElButton
        >
      </template>
    </ElDialog>
  </div>
</template>

<script setup lang="ts">
  import { ElButton, ElImage, ElMessage, ElMessageBox, ElTag } from 'element-plus'
  import { useRoute, useRouter } from 'vue-router'
  import defaultAvatar from '@imgs/user/avatar.webp'
  import {
    fetchOpsFreezeUser,
    fetchOpsUnfreezeUser,
    fetchOpsUpdateUserRemark,
    fetchOpsUserDetail,
    fetchOpsUserList,
    type OpsUserAlert,
    type OpsUserItem
  } from '@/api/ops'
  import { useTableColumns } from '@/hooks/core/useTableColumns'
  import { useUserStore } from '@/store/modules/user'

  defineOptions({ name: 'OpsUsers' })

  const route = useRoute()
  const router = useRouter()
  const userStore = useUserStore()
  const adminName = computed(
    () => userStore.getUserInfo.nickName || userStore.getUserInfo.userName || '运营'
  )

  const loading = ref(false)
  const acting = ref(false)
  const records = ref<OpsUserItem[]>([])
  const pagination = reactive({ current: 1, size: 10, total: 0 })
  const searchForm = reactive({
    keyword: '',
    status: '' as '' | 'normal' | 'frozen',
    planType: '',
    alert: '' as OpsUserAlert
  })
  const freezeVisible = ref(false)
  const freezeReason = ref('')
  const freezeTarget = ref<OpsUserItem | null>(null)
  const detailVisible = ref(false)
  const detail = ref<OpsUserItem | null>(null)
  const remarkDraft = ref('')

  const applyQueryAlert = () => {
    const a = String(route.query.alert || '')
    if (a === 'expireSoon' || a === 'quotaExhausted') {
      searchForm.alert = a
    }
  }

  const searchItems = computed(() => [
    {
      label: '关键词',
      key: 'keyword',
      type: 'input' as const,
      placeholder: '昵称 / 手机号 / ID',
      clearable: true
    },
    {
      label: '账号状态',
      key: 'status',
      type: 'select' as const,
      props: {
        clearable: true,
        options: [
          { label: '正常', value: 'normal' },
          { label: '冻结', value: 'frozen' }
        ]
      }
    },
    {
      label: '套餐',
      key: 'planType',
      type: 'select' as const,
      props: {
        clearable: true,
        options: [
          { label: '试用', value: 'trial' },
          { label: '基础', value: 'basic' },
          { label: '专业', value: 'pro' }
        ]
      }
    },
    {
      label: '预警',
      key: 'alert',
      type: 'select' as const,
      props: {
        clearable: true,
        options: [
          { label: '7天内到期', value: 'expireSoon' },
          { label: '人物额度耗尽', value: 'quotaExhausted' }
        ]
      }
    }
  ])

  // 默认 layout：refresh / size / fullscreen / columns / settings（与脚手架表格头一致）
  const { columns, columnChecks } = useTableColumns<OpsUserItem>(() => [
    { prop: 'id', label: '账号ID', width: 90, formatter: (r) => r.id },
    {
      prop: 'nickName',
      label: '昵称',
      minWidth: 220,
      formatter: (r) =>
        h('div', { class: 'user flex-c' }, [
          h(ElImage, {
            class: 'size-9.5 rounded-md shrink-0',
            src: r.avatarUrl || defaultAvatar,
            previewSrcList: [r.avatarUrl || defaultAvatar],
            previewTeleported: true,
            fit: 'cover'
          }),
          h('div', { class: 'ml-2 min-w-0' }, [
            h('p', { class: 'text-sm text-g-900 truncate leading-5' }, r.nickName || '—'),
            h(
              'p',
              { class: 'text-xs text-g-500 truncate leading-4 mt-0.5' },
              r.email || '未绑定邮箱'
            )
          ])
        ])
    },
    { prop: 'phone', label: '手机号', width: 130, formatter: (r) => r.phone },
    {
      prop: 'registeredAt',
      label: '注册',
      width: 178,
      formatter: (r) => h('span', { class: 'whitespace-nowrap' }, r.registeredAt || '—')
    },
    {
      prop: 'planName',
      label: '套餐',
      width: 100,
      formatter: (r) => r.planName
    },
    {
      prop: 'expireAt',
      label: '到期',
      width: 178,
      formatter: (r) => h('span', { class: 'whitespace-nowrap' }, r.expireAt || '—')
    },
    {
      prop: 'quota',
      label: '人物额度',
      width: 110,
      formatter: (r) => `${r.personUsed}/${r.personLimit}`
    },
    {
      prop: 'status',
      label: '状态',
      width: 90,
      formatter: (r) =>
        h(ElTag, { size: 'small', type: r.status === 'frozen' ? 'danger' : 'success' }, () =>
          r.status === 'frozen' ? '冻结' : '正常'
        )
    },
    {
      prop: 'ops',
      label: '操作',
      width: 180,
      fixed: 'right' as const,
      disabled: true,
      formatter: (r) =>
        h('div', { class: 'flex items-center gap-1' }, [
          h(ElButton, { link: true, type: 'primary', onClick: () => openDetail(r) }, () => '详情'),
          h(
            ElButton,
            {
              link: true,
              type: r.status === 'frozen' ? 'primary' : 'danger',
              onClick: () => (r.status === 'frozen' ? unfreeze(r) : openFreeze(r))
            },
            () => (r.status === 'frozen' ? '解冻' : '冻结')
          )
        ])
    }
  ])

  const load = async () => {
    loading.value = true
    try {
      const res = await fetchOpsUserList({
        current: pagination.current,
        size: pagination.size,
        keyword: searchForm.keyword || undefined,
        status: searchForm.status || undefined,
        planType: searchForm.planType || undefined,
        alert: searchForm.alert || undefined
      })
      records.value = res.records
      pagination.total = res.total
      pagination.current = res.current
      pagination.size = res.size
    } catch (e: any) {
      ElMessage.error(e?.message || '加载失败')
    } finally {
      loading.value = false
    }
  }

  const syncAlertQuery = () => {
    const q = { ...route.query } as Record<string, string>
    if (searchForm.alert) q.alert = searchForm.alert
    else delete q.alert
    router.replace({ query: q })
  }

  const onSearch = () => {
    pagination.current = 1
    syncAlertQuery()
    load()
  }
  const onReset = () => {
    searchForm.keyword = ''
    searchForm.status = ''
    searchForm.planType = ''
    searchForm.alert = ''
    pagination.current = 1
    syncAlertQuery()
    load()
  }
  const onSizeChange = (size: number) => {
    pagination.size = size
    pagination.current = 1
    load()
  }
  const onPageChange = (page: number) => {
    pagination.current = page
    load()
  }

  const openDetail = async (row: OpsUserItem) => {
    try {
      detail.value = await fetchOpsUserDetail(row.id)
      remarkDraft.value = detail.value.remark || ''
      detailVisible.value = true
    } catch (e: any) {
      ElMessage.error(e?.message || '加载详情失败')
    }
  }

  const saveRemark = async () => {
    if (!detail.value) return
    acting.value = true
    try {
      detail.value = await fetchOpsUpdateUserRemark(detail.value.id, remarkDraft.value)
      ElMessage.success('备注已保存')
      await load()
    } catch (e: any) {
      ElMessage.error(e?.message || '保存失败')
    } finally {
      acting.value = false
    }
  }

  const openFreeze = (row: OpsUserItem) => {
    freezeTarget.value = row
    freezeReason.value = ''
    freezeVisible.value = true
  }

  const confirmFreeze = async () => {
    if (!freezeTarget.value) return
    if (!freezeReason.value.trim()) {
      ElMessage.warning('请填写冻结原因')
      return
    }
    acting.value = true
    try {
      await fetchOpsFreezeUser(freezeTarget.value.id, freezeReason.value, adminName.value)
      ElMessage.success('已冻结')
      freezeVisible.value = false
      await load()
    } catch (e: any) {
      ElMessage.error(e?.message || '操作失败')
    } finally {
      acting.value = false
    }
  }

  const unfreeze = async (row: OpsUserItem) => {
    try {
      await ElMessageBox.confirm(`确定解冻「${row.nickName}」？`, '解冻账号', { type: 'warning' })
      await fetchOpsUnfreezeUser(row.id, adminName.value)
      ElMessage.success('已解冻')
      await load()
    } catch (e: any) {
      if (e === 'cancel' || e === 'close') return
      ElMessage.error(e?.message || '操作失败')
    }
  }

  const onExport = () => {
    if (!records.value.length) {
      ElMessage.warning('当前页无数据可导出')
      return
    }
    const header = [
      '账号ID',
      '昵称',
      '邮箱',
      '手机号',
      '注册时间',
      '套餐',
      '到期',
      '人物已用',
      '人物上限',
      '存储已用MB',
      '存储上限MB',
      '状态',
      '冻结原因',
      '备注'
    ]
    const lines = records.value.map((r) =>
      [
        r.id,
        r.nickName,
        r.email || '',
        r.phone,
        r.registeredAt,
        r.planName,
        r.expireAt || '',
        r.personUsed,
        r.personLimit,
        r.storageUsedMb,
        r.storageLimitMb,
        r.status === 'frozen' ? '冻结' : '正常',
        r.freezeReason || '',
        r.remark || ''
      ]
        .map((c) => `"${String(c).replace(/"/g, '""')}"`)
        .join(',')
    )
    const bom = '\uFEFF'
    const blob = new Blob([bom + header.join(',') + '\n' + lines.join('\n')], {
      type: 'text/csv;charset=utf-8'
    })
    const url = URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    a.download = `ops-users-${Date.now()}.csv`
    a.click()
    URL.revokeObjectURL(url)
    ElMessage.success('已导出当前页')
  }

  watch(
    () => route.query.alert,
    () => {
      applyQueryAlert()
      pagination.current = 1
      load()
    }
  )

  onMounted(() => {
    applyQueryAlert()
    load()
  })
</script>
