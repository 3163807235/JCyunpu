<!-- 订单列表 · §2.3 后台页面 04 Tab2 · 详情/备注/退款 -->
<template>
  <div class="ops-orders art-full-height art-page-view">
    <ArtSearchBar v-model="searchForm" :items="searchItems" @search="onSearch" @reset="onReset" />

    <ElCard class="art-table-card mt-3" shadow="never">
      <ArtTableHeader v-model:columns="columnChecks" :loading="loading" @refresh="load" />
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
      title="订单详情"
      width="560px"
      align-center
      destroy-on-close
    >
      <template v-if="detail">
        <ElDescriptions :column="1" border>
          <ElDescriptionsItem label="订单号">{{ detail.orderNo }}</ElDescriptionsItem>
          <ElDescriptionsItem label="用户">
            {{ detail.userNick }} / {{ detail.userPhone }}
          </ElDescriptionsItem>
          <ElDescriptionsItem label="商品">{{ detail.productName }}</ElDescriptionsItem>
          <ElDescriptionsItem label="金额">¥{{ detail.amount }}</ElDescriptionsItem>
          <ElDescriptionsItem label="支付方式">
            {{ payMethodLabel(detail.paymentMethod) }}
          </ElDescriptionsItem>
          <ElDescriptionsItem label="状态">
            {{ payStatusLabel(detail.paymentStatus) }}
          </ElDescriptionsItem>
          <ElDescriptionsItem label="创建时间">{{ detail.createdAt }}</ElDescriptionsItem>
          <ElDescriptionsItem label="支付时间">{{ detail.paidAt || '—' }}</ElDescriptionsItem>
          <ElDescriptionsItem v-if="detail.refundReason" label="退款原因">
            {{ detail.refundReason }}
          </ElDescriptionsItem>
          <ElDescriptionsItem v-if="detail.refundedAt" label="退款时间">
            {{ detail.refundedAt }}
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
              placeholder="售后说明，写入审计"
            />
          </ElFormItem>
        </ElForm>
      </template>
      <template #footer>
        <ElButton @click="detailVisible = false">关闭</ElButton>
        <ElButton type="primary" :loading="acting" v-ripple @click="saveRemark">保存备注</ElButton>
        <ElButton
          v-if="detail?.paymentStatus === 1"
          type="danger"
          :loading="acting"
          v-ripple
          @click="openRefund"
        >
          售后退款
        </ElButton>
      </template>
    </ElDialog>

    <ElDialog v-model="refundVisible" title="售后退款" width="440px" align-center destroy-on-close>
      <p class="text-sm text-g-600 mb-3">
        将订单标记为已退款并写审计。额度不自动冲正，请人工核对订阅。
      </p>
      <ElForm label-position="top">
        <ElFormItem label="退款原因" required>
          <ElInput
            v-model="refundReason"
            type="textarea"
            :rows="3"
            maxlength="256"
            show-word-limit
          />
        </ElFormItem>
      </ElForm>
      <template #footer>
        <ElButton @click="refundVisible = false">取消</ElButton>
        <ElButton type="danger" :loading="acting" v-ripple @click="confirmRefund">确认退款</ElButton>
      </template>
    </ElDialog>
  </div>
</template>

<script setup lang="ts">
  import { ElButton, ElImage, ElMessage, ElTag } from 'element-plus'
  import { useRoute } from 'vue-router'
  import defaultAvatar from '@imgs/user/avatar.webp'
  import {
    fetchOpsOrderList,
    fetchOpsRefundOrder,
    fetchOpsUpdateOrderRemark,
    type OpsOrderItem
  } from '@/api/ops'
  import { useTableColumns } from '@/hooks/core/useTableColumns'

  defineOptions({ name: 'OpsOrders' })

  const route = useRoute()
  const loading = ref(false)
  const acting = ref(false)
  const records = ref<OpsOrderItem[]>([])
  const pagination = reactive({ current: 1, size: 10, total: 0 })
  const searchForm = reactive<{
    paymentStatus: Api.Subscription.PaymentStatus | ''
    keyword: string
  }>({
    paymentStatus: '',
    keyword: ''
  })

  const applyQuery = () => {
    const ps = route.query.paymentStatus
    if (ps === '0' || ps === '1' || ps === '2' || ps === '3' || ps === '4') {
      searchForm.paymentStatus = Number(ps) as Api.Subscription.PaymentStatus
    }
  }
  const detailVisible = ref(false)
  const detail = ref<OpsOrderItem | null>(null)
  const remarkDraft = ref('')
  const refundVisible = ref(false)
  const refundReason = ref('')

  const payStatusLabel = (s: Api.Subscription.PaymentStatus) =>
    ({ 0: '待支付', 1: '已支付', 2: '已取消', 3: '已退款', 4: '超时' })[s] || String(s)

  const payMethodLabel = (m?: string) =>
    ({ wechat: '微信', alipay: '支付宝', balance: '余额', manual: '人工' } as Record<string, string>)[
      m || ''
    ] || '—'

  const statusTagType = (
    s: Api.Subscription.PaymentStatus
  ): 'success' | 'warning' | 'info' | 'danger' => {
    if (s === 1) return 'success'
    if (s === 0) return 'warning'
    if (s === 3) return 'danger'
    return 'info'
  }

  const searchItems = computed(() => [
    {
      label: '关键词',
      key: 'keyword',
      type: 'input' as const,
      placeholder: '订单号 / 商品 / 用户',
      clearable: true
    },
    {
      label: '支付状态',
      key: 'paymentStatus',
      type: 'select' as const,
      props: {
        clearable: true,
        options: [
          { label: '待支付', value: 0 },
          { label: '已支付', value: 1 },
          { label: '已取消', value: 2 },
          { label: '已退款', value: 3 },
          { label: '超时', value: 4 }
        ]
      }
    }
  ])

  // 默认 layout：refresh / size / fullscreen / columns / settings；用户列对齐脚手架用户名样式
  const { columns, columnChecks } = useTableColumns<OpsOrderItem>(() => [
    {
      prop: 'orderNo',
      label: '订单号',
      minWidth: 168,
      formatter: (r) => h('span', { class: 'whitespace-nowrap' }, r.orderNo)
    },
    {
      prop: 'user',
      label: '用户',
      minWidth: 200,
      formatter: (r) =>
        h('div', { class: 'user flex-c' }, [
          h(ElImage, {
            class: 'size-9.5 rounded-md shrink-0',
            src: defaultAvatar,
            previewSrcList: [defaultAvatar],
            previewTeleported: true,
            fit: 'cover'
          }),
          h('div', { class: 'ml-2 min-w-0' }, [
            h('p', { class: 'text-sm text-g-900 truncate leading-5' }, r.userNick || '—'),
            h(
              'p',
              { class: 'text-xs text-g-500 truncate leading-4 mt-0.5' },
              r.userPhone || '—'
            )
          ])
        ])
    },
    {
      prop: 'productName',
      label: '套餐/商品',
      minWidth: 140,
      formatter: (r) => r.productName
    },
    {
      prop: 'amount',
      label: '金额',
      width: 100,
      formatter: (r) => `¥${r.amount}`
    },
    {
      prop: 'paymentMethod',
      label: '支付方式',
      width: 100,
      formatter: (r) => payMethodLabel(r.paymentMethod)
    },
    {
      prop: 'paymentStatus',
      label: '状态',
      width: 100,
      formatter: (r) =>
        h(ElTag, { size: 'small', type: statusTagType(r.paymentStatus) }, () =>
          payStatusLabel(r.paymentStatus)
        )
    },
    {
      prop: 'createdAt',
      label: '创建时间',
      width: 178,
      formatter: (r) => h('span', { class: 'whitespace-nowrap' }, r.createdAt || '—')
    },
    {
      prop: 'paidAt',
      label: '支付时间',
      width: 178,
      formatter: (r) => h('span', { class: 'whitespace-nowrap' }, r.paidAt || '—')
    },
    {
      prop: 'ops',
      label: '操作',
      width: 90,
      fixed: 'right' as const,
      disabled: true,
      formatter: (r) =>
        h(ElButton, { link: true, type: 'primary', onClick: () => openDetail(r) }, () => '详情')
    }
  ])

  const load = async () => {
    loading.value = true
    try {
      const res = await fetchOpsOrderList({
        current: pagination.current,
        size: pagination.size,
        paymentStatus: searchForm.paymentStatus === '' ? undefined : searchForm.paymentStatus,
        keyword: searchForm.keyword || undefined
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

  const onSearch = () => {
    pagination.current = 1
    load()
  }
  const onReset = () => {
    searchForm.paymentStatus = ''
    searchForm.keyword = ''
    pagination.current = 1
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
  const openDetail = (row: OpsOrderItem) => {
    detail.value = row
    remarkDraft.value = row.adminRemark || ''
    detailVisible.value = true
  }

  const saveRemark = async () => {
    if (!detail.value) return
    acting.value = true
    try {
      detail.value = await fetchOpsUpdateOrderRemark(detail.value.id, remarkDraft.value)
      ElMessage.success('备注已保存')
      await load()
    } catch (e: any) {
      ElMessage.error(e?.message || '保存失败')
    } finally {
      acting.value = false
    }
  }

  const openRefund = () => {
    refundReason.value = ''
    refundVisible.value = true
  }

  const confirmRefund = async () => {
    if (!detail.value) return
    if (!refundReason.value.trim()) {
      ElMessage.warning('请填写退款原因')
      return
    }
    acting.value = true
    try {
      detail.value = await fetchOpsRefundOrder(detail.value.id, refundReason.value)
      ElMessage.success('已标记退款')
      refundVisible.value = false
      await load()
    } catch (e: any) {
      ElMessage.error(e?.message || '退款失败')
    } finally {
      acting.value = false
    }
  }

  onMounted(() => {
    applyQuery()
    load()
  })
</script>
