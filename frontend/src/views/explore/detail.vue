<!-- 寻根 · 公开族谱只读详情 · 产品 §1.8 / 官网 §2.3 -->
<template>
  <LandingShell :page-title="pageTitle">
    <section class="page-hero fade-in">
      <div class="container explore-detail-hero">
        <h1>{{ data?.genealogy.name || (loading ? '加载中…' : '公开族谱') }}</h1>
        <p>家传云谱 · 公开浏览；在世人物已脱敏，不可编辑导出。</p>
      </div>
    </section>

    <section class="section explore-body">
      <div v-loading="loading" class="container">
        <ElAlert v-if="error" type="error" :closable="false" :title="error" class="mb-4!" />

        <template v-if="data">
          <div class="explore-panel">
            <h2 class="explore-panel__title">
              族谱概要
              <PageTipIcon
                content="族谱已全网公开时展示未删除人物；在世按最严格脱敏。可切换人员一览与世系图。"
              />
            </h2>
            <ElDescriptions :column="2" border>
              <ElDescriptionsItem label="姓氏">{{
                data.genealogy.surname || '—'
              }}</ElDescriptionsItem>
              <ElDescriptionsItem label="堂号">{{
                data.genealogy.hallName || '—'
              }}</ElDescriptionsItem>
              <ElDescriptionsItem label="始祖">{{
                data.genealogy.ancestor || '—'
              }}</ElDescriptionsItem>
              <ElDescriptionsItem label="可见人物">{{ data.persons.length }}</ElDescriptionsItem>
            </ElDescriptions>
          </div>

          <div class="explore-panel explore-panel--tabs">
            <ElTabs v-model="activeTab">
              <ElTabPane label="人员一览" name="list">
                <ElTable :data="data.persons" stripe max-height="480">
                  <ElTableColumn prop="generation" label="世" width="70">
                    <template #default="{ row }">第{{ row.generation }}世</template>
                  </ElTableColumn>
                  <ElTableColumn prop="nameWei" label="名讳" min-width="100" />
                  <ElTableColumn prop="zibei" label="字辈" width="80">
                    <template #default="{ row }">{{ row.zibei || '—' }}</template>
                  </ElTableColumn>
                  <ElTableColumn label="在世" width="80">
                    <template #default="{ row }">{{
                      row.isAlive === 1 ? '在世' : '已故'
                    }}</template>
                  </ElTableColumn>
                  <ElTableColumn prop="birthDate" label="生年" min-width="120">
                    <template #default="{ row }">{{ row.birthDate || '—' }}</template>
                  </ElTableColumn>
                </ElTable>
                <ElEmpty
                  v-if="!data.persons.length"
                  description="暂无可见人物（私密人物不对外展示）"
                />
              </ElTabPane>

              <ElTabPane label="世系图" name="tree">
                <div class="explore-tree-toolbar">
                  <ElButton size="small" :disabled="!treeData" @click="chartRef?.fitView()">
                    <ArtSvgIcon icon="ri:focus-3-line" class="mr-1" />
                    适配视口
                  </ElButton>
                  <ElButton size="small" :disabled="!treeData" @click="chartRef?.expandAll()">
                    <ArtSvgIcon icon="ri:node-tree" class="mr-1" />
                    全部展开
                  </ElButton>
                  <ElButton size="small" :disabled="!treeData" @click="chartRef?.collapseAll()">
                    <ArtSvgIcon icon="ri:collapse-diagonal-line" class="mr-1" />
                    全部折叠
                  </ElButton>
                </div>
                <div class="explore-tree-wrap">
                  <FamilyTreeChart
                    v-if="treeData"
                    ref="chartRef"
                    class="explore-family-chart"
                    :data="treeData"
                    v-model:collapsed="collapsed"
                    spouse-format="full"
                    :sp-gap="10"
                    :show-rank="true"
                    :show-inherit="true"
                    :show-ruler="false"
                    :enable-fold="true"
                    :interactive="true"
                    :hover-highlight="true"
                    @layout-ready="onLayoutReady"
                  >
                    <template #empty>
                      <ElEmpty description="暂无世系可展示，请先维护父子关系" />
                    </template>
                  </FamilyTreeChart>
                  <ElEmpty v-else description="暂无世系可展示（需有可见人物及父子关系）" />
                </div>
              </ElTabPane>
            </ElTabs>
          </div>
        </template>
      </div>
    </section>
  </LandingShell>
</template>

<script setup lang="ts">
  import { useRoute } from 'vue-router'
  import { FamilyTreeChart } from 'family-tree-chart'
  import type { FamilyNode } from 'family-tree-chart'
  import 'family-tree-chart/style.css'
  import LandingShell from '@/views/landing/components/LandingShell.vue'
  import { fetchPublicGenealogyDetail } from '@/api/explore'
  import { buildFamilyTree } from '@/utils/genealogy/family-tree'

  defineOptions({ name: 'ExploreDetail' })

  const route = useRoute()
  const loading = ref(false)
  const error = ref('')
  const data = ref<Api.Explore.Detail | null>(null)
  const activeTab = ref('list')
  const treeData = ref<FamilyNode | null>(null)
  const collapsed = ref<string[]>([])
  const chartRef = ref<{
    fitView: () => void
    expandAll: () => void
    collapseAll: () => void
  } | null>(null)

  const pageTitle = computed(() =>
    data.value?.genealogy.name
      ? `${data.value.genealogy.name} - 寻根 - 家传云谱`
      : '公开族谱 - 寻根 - 家传云谱'
  )

  const onLayoutReady = () => {
    nextTick(() => chartRef.value?.fitView())
  }

  const rebuildTree = () => {
    if (!data.value?.persons?.length) {
      treeData.value = null
      return
    }
    const genealogyId = data.value.genealogy.id
    const persons: Api.Person.Item[] = data.value.persons.map((p) => ({
      id: p.id,
      genealogyId,
      personNo: p.personNo,
      generation: p.generation,
      nameWei: p.nameWei,
      gender: p.gender,
      xingdi: p.xingdi,
      zibei: p.zibei,
      isAlive: p.isAlive,
      birthDate: p.birthDate,
      deathDate: p.deathDate,
      privacyLevel: 1,
      reviewStatus: 0,
      createdAt: ''
    }))
    const rels: Api.Relationship.Item[] = (data.value.relations || []).map((r) => ({
      id: r.id,
      genealogyId,
      fromPersonId: r.fromPersonId,
      toPersonId: r.toPersonId,
      relType: r.relType,
      createdAt: ''
    }))
    collapsed.value = []
    treeData.value = buildFamilyTree(persons, rels)
  }

  const load = async () => {
    const id = Number(route.params.id)
    if (!id) {
      error.value = '缺少族谱编号'
      return
    }
    loading.value = true
    error.value = ''
    data.value = null
    treeData.value = null
    try {
      data.value = await fetchPublicGenealogyDetail(id)
      if (!data.value.relations) data.value.relations = []
      rebuildTree()
      if (data.value?.genealogy.name) {
        document.title = `${data.value.genealogy.name} - 寻根 - 家传云谱`
      }
    } catch (e: any) {
      error.value = e?.message || '无法打开公开族谱'
    } finally {
      loading.value = false
    }
  }

  watch(activeTab, (tab) => {
    if (tab === 'tree') nextTick(() => chartRef.value?.fitView())
  })

  onMounted(load)
  watch(() => route.params.id, load)
</script>
