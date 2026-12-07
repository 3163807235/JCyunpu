<!-- 业务统计图表 · §2.3 后台页面 01 -->
<template>
  <ElRow :gutter="16" class="mb-4">
    <ElCol :xs="24" :lg="14">
      <div class="art-card p-5 mb-4 lg:mb-0 h-full min-h-90">
        <div class="flex-cb mb-3">
          <div>
            <h3 class="text-base font-medium">增长与营收趋势</h3>
            <p class="text-xs text-g-500 mt-1">近 14 日 · 用户 / 族谱 / 订单营收</p>
          </div>
        </div>
        <ArtLineChart
          height="16rem"
          :loading="loading"
          :data="lineSeries"
          :xAxisData="xAxis"
          :colors="lineColors"
          :showAreaColor="true"
          :showLegend="true"
          legend-position="top"
          :smooth="true"
        />
      </div>
    </ElCol>
    <ElCol :xs="24" :lg="10">
      <div class="art-card p-5 h-full min-h-90">
        <div class="mb-3">
          <h3 class="text-base font-medium">修谱阶段分布</h3>
          <p class="text-xs text-g-500 mt-1">五步成谱 · 全平台项目</p>
        </div>
        <ArtRingChart
          height="14rem"
          :loading="loading"
          :data="ringData"
          :showLegend="true"
          legend-position="bottom"
          :center-text="String(projectTotal)"
        />
        <div class="grid grid-cols-2 gap-2 mt-2">
          <div
            v-for="s in stageRows"
            :key="s.stage"
            class="flex-cb text-xs px-2 py-1.5 rounded-lg bg-g-50/80"
          >
            <span class="text-g-600">{{ s.label }}</span>
            <span class="font-medium tabular-nums">{{ s.count }}</span>
          </div>
        </div>
      </div>
    </ElCol>
  </ElRow>
</template>

<script setup lang="ts">
  import type { OpsDashboardStats } from '@/api/ops'
  import type { LineDataItem } from '@/types/component/chart'

  const props = defineProps<{
    stats: OpsDashboardStats | null
    loading?: boolean
  }>()

  const STAGE_LABELS: Record<number, string> = {
    1: '项目启动',
    2: '内容编排',
    3: '校对',
    4: '智能排版',
    5: '发布归档'
  }

  const trends = computed(() => props.stats?.trends ?? [])

  const xAxis = computed(() =>
    trends.value.map((t) => {
      const parts = t.date.split('-')
      return parts.length === 3 ? `${parts[1]}-${parts[2]}` : t.date
    })
  )

  // 须为可解析的 hex（ArtLineChart 区域渐变会走 hexToRgba）；营收用琥珀金提高对比
  const lineColors = ['#409EFF', '#5B8FF9', '#E6A23C']

  const lineSeries = computed<LineDataItem[]>(() => [
    {
      name: '新增用户',
      data: trends.value.map((t) => Number(t.users || 0)),
      showAreaColor: true
    },
    {
      name: '新增族谱',
      data: trends.value.map((t) => Number(t.genealogies || 0))
    },
    {
      name: '营收(元)',
      data: trends.value.map((t) => Number(t.revenue || 0)),
      showAreaColor: true,
      lineWidth: 3
    }
  ])

  const stageRows = computed(() => {
    const c = props.stats?.stageCounts || {}
    return [1, 2, 3, 4, 5].map((stage) => ({
      stage,
      label: STAGE_LABELS[stage],
      count: Number(c[stage] ?? 0)
    }))
  })

  const ringData = computed(() => stageRows.value.map((s) => ({ name: s.label, value: s.count })))

  const projectTotal = computed(() => props.stats?.projectTotal ?? 0)
</script>
