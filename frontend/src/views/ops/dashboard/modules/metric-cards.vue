<!-- 平台全局指标 · §2.3 后台页面 01 -->
<template>
  <ElRow :gutter="16" class="mb-4">
    <ElCol v-for="item in cards" :key="item.label" :xs="12" :sm="12" :md="8" :lg="4">
      <button
        type="button"
        class="art-card relative flex flex-col justify-center w-full h-32 px-5 mb-4 text-left tad-300 hover:border-theme"
        @click="item.onClick?.()"
      >
        <span class="text-g-700 text-sm">{{ item.label }}</span>
        <ArtCountTo
          class="text-[26px] font-medium mt-2"
          :target="item.value"
          :decimals="item.decimals ?? 0"
          :suffix="item.suffix || ''"
          :duration="1200"
        />
        <span class="text-xs text-g-500 mt-1">{{ item.hint }}</span>
        <div class="absolute top-0 bottom-0 right-5 m-auto size-12 rounded-xl flex-cc bg-theme/10">
          <ArtSvgIcon :icon="item.icon" class="text-xl text-theme" />
        </div>
      </button>
    </ElCol>
  </ElRow>
</template>

<script setup lang="ts">
  import type { OpsDashboardStats } from '@/api/ops'

  const props = defineProps<{
    stats: OpsDashboardStats | null
    onNavigate: (path: string) => void
  }>()

  const cards = computed(() => {
    const s = props.stats
    return [
      {
        label: '注册用户',
        icon: 'ri:user-line',
        value: s?.userTotal ?? 0,
        hint: `付费用户 ${s?.paidUserCount ?? 0}`,
        onClick: () => props.onNavigate('/ops/users')
      },
      {
        label: '有效修谱用户',
        icon: 'ri:user-star-line',
        value: s?.activeGenealogyUsers ?? 0,
        hint: '拥有活跃族谱',
        onClick: () => props.onNavigate('/ops/users')
      },
      {
        label: '总族谱数',
        icon: 'ri:book-2-line',
        value: s?.genealogyTotal ?? 0,
        hint: `修谱项目 ${s?.projectTotal ?? 0}`
      },
      {
        label: '人物录入量',
        icon: 'ri:group-line',
        value: s?.personTotal ?? 0,
        hint: '未含回收站'
      },
      {
        label: '即将过期',
        icon: 'ri:alarm-warning-line',
        value: s?.expireSoonCount ?? 0,
        hint: '7 天内到期 · 点击筛选',
        onClick: () => props.onNavigate('/ops/users?alert=expireSoon')
      },
      {
        label: '额度耗尽',
        icon: 'ri:error-warning-line',
        value: s?.quotaExhaustedCount ?? 0,
        hint: '人物额度用尽 · 点击筛选',
        onClick: () => props.onNavigate('/ops/users?alert=quotaExhausted')
      },
      {
        label: '附件存储',
        icon: 'ri:hard-drive-2-line',
        value: Number(s?.storageUsedMb ?? 0),
        decimals: 1,
        suffix: ' MB',
        hint: '全平台占用'
      },
      {
        label: '续修项目',
        icon: 'ri:refresh-line',
        value: s?.continuationCount ?? 0,
        hint: '模型预留统计 · V1.5 能力'
      }
    ]
  })
</script>
