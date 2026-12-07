<!-- 风险与异动台账 + 快捷操作 · §2.3 后台页面 01 -->
<template>
  <ElRow :gutter="16">
    <ElCol :xs="24" :lg="16">
      <div class="art-card p-5 mb-4 lg:mb-0">
        <div class="flex-cb mb-4">
          <div>
            <h3 class="text-base font-medium">近期风险与异动</h3>
            <p class="text-xs text-g-500 mt-1">预警标红高亮 · 点击行下钻</p>
          </div>
          <ElButton text type="primary" @click="onNavigate('/ops/audit')">全部审计</ElButton>
        </div>

        <div v-if="!items.length" class="py-10 text-center text-sm text-g-400">暂无异动记录</div>
        <ul v-else class="space-y-2">
          <li v-for="(row, idx) in items" :key="`${row.title}-${idx}`">
            <button
              type="button"
              class="w-full flex items-start gap-3 rounded-xl border px-3 py-3 text-left tad-300 hover:border-theme"
              :class="rowClass(row.level)"
              @click="goRisk(row)"
            >
              <div
                class="mt-0.5 size-9 shrink-0 rounded-lg flex-cc"
                :class="iconWrapClass(row.level)"
              >
                <ArtSvgIcon :icon="iconOf(row.level)" class="text-base" />
              </div>
              <div class="min-w-0 flex-1">
                <div class="flex-cb gap-2">
                  <span class="text-sm font-medium truncate">{{ row.title }}</span>
                  <ElTag v-if="row.count > 0 && row.level !== 'info'" size="small" :type="tagType(row.level)">
                    {{ row.count }}
                  </ElTag>
                </div>
                <p class="text-xs text-g-500 mt-1 line-clamp-2">{{ row.summary }}</p>
              </div>
              <ArtSvgIcon icon="ri:arrow-right-s-line" class="text-g-400 mt-1 shrink-0" />
            </button>
          </li>
        </ul>
      </div>
    </ElCol>

    <ElCol :xs="24" :lg="8">
      <div class="art-card p-5 h-full">
        <h3 class="text-base font-medium mb-1">快捷操作</h3>
        <p class="text-xs text-g-500 mb-4">MVP 已上线入口；审核/工单等标注后续版本</p>
        <div class="grid grid-cols-2 gap-3">
          <button
            v-for="act in actions"
            :key="act.label"
            type="button"
            class="rounded-xl border border-g-200/80 px-3 py-4 text-left tad-300"
            :class="
              act.disabled
                ? 'opacity-55 cursor-not-allowed'
                : 'hover:border-theme hover:bg-theme/5'
            "
            :disabled="act.disabled"
            @click="!act.disabled && onNavigate(act.path)"
          >
            <div class="size-9 rounded-lg flex-cc bg-theme/10 mb-2">
              <ArtSvgIcon :icon="act.icon" class="text-theme text-lg" />
            </div>
            <p class="text-sm font-medium">{{ act.label }}</p>
            <p class="text-xs text-g-400 mt-1">{{ act.hint }}</p>
          </button>
        </div>

        <div class="mt-5 rounded-xl bg-g-50/80 px-3 py-3">
          <p class="text-xs text-g-600 flex items-start gap-2">
            <ArtSvgIcon icon="ri:information-line" class="mt-0.5 shrink-0" />
            <span
              >内容审核、工单客服、系统配置完整能力按产品文档属后续迭代；MVP
              运营最小集为工作台 / 用户 / 订单 / 审计。</span
            >
          </p>
        </div>
      </div>
    </ElCol>
  </ElRow>
</template>

<script setup lang="ts">
  import type { OpsDashboardRiskItem } from '@/api/ops'

  const props = defineProps<{
    items: OpsDashboardRiskItem[]
    onNavigate: (path: string) => void
  }>()

  const actions = [
    { label: '用户管理', hint: '冻结 / 解冻', icon: 'ri:user-settings-line', path: '/ops/users' },
    { label: '订单管理', hint: '全平台订单', icon: 'ri:bill-line', path: '/ops/orders' },
    { label: '审计日志', hint: '只增不删', icon: 'ri:file-list-3-line', path: '/ops/audit' },
    {
      label: '内容审核',
      hint: 'V1.5+',
      icon: 'ri:shield-check-line',
      path: '/ops/audit',
      disabled: true
    },
    {
      label: '工单处理',
      hint: 'V1.5+',
      icon: 'ri:customer-service-2-line',
      path: '/ops/audit',
      disabled: true
    },
    {
      label: '系统配置',
      hint: 'V1.5+',
      icon: 'ri:settings-3-line',
      path: '/ops/audit',
      disabled: true
    }
  ]

  const goRisk = (row: OpsDashboardRiskItem) => {
    if (row.action === 'orders') {
      props.onNavigate('/ops/orders')
      return
    }
    if (row.action === 'audit') {
      props.onNavigate('/ops/audit')
      return
    }
    // 用户风险：按标题下钻到预警筛选
    if (row.title.includes('额度')) {
      props.onNavigate('/ops/users?alert=quotaExhausted')
      return
    }
    if (row.title.includes('过期')) {
      props.onNavigate('/ops/users?alert=expireSoon')
      return
    }
    props.onNavigate('/ops/users')
  }

  const iconOf = (level: string) => {
    if (level === 'danger') return 'ri:alarm-warning-line'
    if (level === 'warning') return 'ri:error-warning-line'
    return 'ri:history-line'
  }

  const tagType = (level: string) => {
    if (level === 'danger') return 'danger'
    if (level === 'warning') return 'warning'
    return 'info'
  }

  const rowClass = (level: string) => {
    if (level === 'danger') return 'border-danger/30 bg-danger/5'
    if (level === 'warning') return 'border-warning/30 bg-warning/5'
    return 'border-g-200/80'
  }

  const iconWrapClass = (level: string) => {
    if (level === 'danger') return 'bg-danger/10 text-danger'
    if (level === 'warning') return 'bg-warning/10 text-warning'
    return 'bg-theme/10 text-theme'
  }
</script>
