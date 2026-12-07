<!-- 商业化数据 · 日/周/月切换 · §2.3 后台页面 01 -->
<template>
  <div class="art-card p-5 mb-4">
    <div class="flex-cb flex-wrap gap-3 mb-4">
      <div>
        <h3 class="text-base font-medium">商业化数据</h3>
        <p class="text-xs text-g-500 mt-1">订单数与营收 · 点击卡片进入订单管理</p>
      </div>
      <ElRadioGroup v-model="range" size="small">
        <ElRadioButton value="day">今日</ElRadioButton>
        <ElRadioButton value="week">近7日</ElRadioButton>
        <ElRadioButton value="month">本月</ElRadioButton>
      </ElRadioGroup>
    </div>

    <ElRow :gutter="16">
      <ElCol :xs="24" :sm="8">
        <button
          type="button"
          class="w-full rounded-xl border border-g-200/80 bg-g-50/60 px-4 py-4 text-left tad-300 hover:border-theme mb-3 sm:mb-0"
          @click="onNavigate('/ops/orders?paymentStatus=1')"
        >
          <p class="text-xs text-g-500">{{ rangeLabel }}订单</p>
          <ArtCountTo class="text-2xl font-medium mt-1" :target="current.count" :duration="1000" />
        </button>
      </ElCol>
      <ElCol :xs="24" :sm="8">
        <button
          type="button"
          class="w-full rounded-xl border border-g-200/80 bg-g-50/60 px-4 py-4 text-left tad-300 hover:border-theme mb-3 sm:mb-0"
          @click="onNavigate('/ops/orders')"
        >
          <p class="text-xs text-g-500">{{ rangeLabel }}营收</p>
          <ArtCountTo
            class="text-2xl font-medium mt-1"
            :target="current.amount"
            :decimals="0"
            prefix="¥"
            :duration="1000"
          />
        </button>
      </ElCol>
      <ElCol :xs="24" :sm="8">
        <button
          type="button"
          class="w-full rounded-xl border border-g-200/80 bg-g-50/60 px-4 py-4 text-left tad-300 hover:border-theme"
          @click="onNavigate('/ops/users')"
        >
          <p class="text-xs text-g-500">付费用户</p>
          <ArtCountTo
            class="text-2xl font-medium mt-1"
            :target="stats?.paidUserCount ?? 0"
            :duration="1000"
          />
          <p class="text-xs text-g-400 mt-1">含基础/专业等非试用套餐</p>
        </button>
      </ElCol>
    </ElRow>
  </div>
</template>

<script setup lang="ts">
  import type { OpsDashboardStats } from '@/api/ops'

  const props = defineProps<{
    stats: OpsDashboardStats | null
    onNavigate: (path: string) => void
  }>()

  type Range = 'day' | 'week' | 'month'
  const range = ref<Range>('month')

  const rangeLabel = computed(() =>
    range.value === 'day' ? '今日' : range.value === 'week' ? '近7日' : '本月'
  )

  const current = computed(() => {
    const s = props.stats
    if (range.value === 'day') {
      return { count: s?.orderTodayCount ?? 0, amount: s?.orderTodayAmount ?? 0 }
    }
    if (range.value === 'week') {
      return { count: s?.orderWeekCount ?? 0, amount: s?.orderWeekAmount ?? 0 }
    }
    return { count: s?.orderMonthCount ?? 0, amount: s?.orderMonthAmount ?? 0 }
  })
</script>
