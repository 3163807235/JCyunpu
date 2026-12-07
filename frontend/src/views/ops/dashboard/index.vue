<!-- 运营工作台 · §2.3 后台页面 01 · 模块 N1 -->
<template>
  <div v-loading="loading" class="ops-dashboard">
    <div class="flex-cb flex-wrap gap-3 mb-4 px-1">
      <div>
        <h2 class="text-lg font-medium">运营工作台</h2>
        <p class="text-xs text-g-500 mt-1">平台全局数据 · 商业化 · 阶段分布 · 风险异动</p>
      </div>
      <ElButton :loading="loading" @click="load">
        <ArtSvgIcon icon="ri:refresh-line" class="mr-1" />
        刷新
      </ElButton>
    </div>

    <MetricCards :stats="stats" :on-navigate="go" />
    <CommerceStrip :stats="stats" :on-navigate="go" />
    <ChartsPanel :stats="stats" :loading="loading" />
    <RiskLedger :items="stats?.risks ?? []" :on-navigate="go" />
  </div>
</template>

<script setup lang="ts">
  import { ElMessage } from 'element-plus'
  import { useRouter } from 'vue-router'
  import { fetchOpsDashboard, type OpsDashboardStats } from '@/api/ops'
  import MetricCards from './modules/metric-cards.vue'
  import CommerceStrip from './modules/commerce-strip.vue'
  import ChartsPanel from './modules/charts-panel.vue'
  import RiskLedger from './modules/risk-ledger.vue'

  defineOptions({ name: 'OpsDashboard' })

  const router = useRouter()
  const loading = ref(false)
  const stats = ref<OpsDashboardStats | null>(null)

  const go = (path: string) => {
    const [pathname, qs] = path.split('?')
    if (!qs) {
      router.push(pathname)
      return
    }
    const query: Record<string, string> = {}
    new URLSearchParams(qs).forEach((v, k) => {
      query[k] = v
    })
    router.push({ path: pathname, query })
  }

  const load = async () => {
    loading.value = true
    try {
      stats.value = await fetchOpsDashboard()
    } catch (e: any) {
      ElMessage.error(e?.message || '加载失败')
    } finally {
      loading.value = false
    }
  }

  onMounted(load)
</script>
