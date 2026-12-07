<!-- 内容编排 · v3.1.6 §3.4 页面 06 · 布局/分页对齐人员列表与校对页 -->
<template>
  <div class="genealogy-compose art-full-height">
    <StageFlowActions class="shrink-0" :page-stage="2" />

    <ElTag v-if="isSimple" class="mb-3 shrink-0 w-fit" size="small" type="info">
      简易模式：推进将跳过校对
    </ElTag>

    <ElCard class="art-table-card compose-main !mt-0" shadow="never">
      <div class="compose-tab-bar">
        <div class="compose-tab-bar__nav" role="tablist">
          <button
            v-for="tab in tabs"
            :key="tab.name"
            type="button"
            role="tab"
            class="compose-tab-bar__item"
            :class="{ 'is-active': activeTab === tab.name }"
            :aria-selected="activeTab === tab.name"
            @click="activeTab = tab.name"
          >
            {{ tab.label }}
          </button>
        </div>
        <div class="compose-tab-bar__actions">
          <button
            type="button"
            class="flex size-8 shrink-0 items-center justify-center rounded-md border-0 bg-g-300/55 text-g-700 cursor-pointer hover:bg-g-300 dark:bg-g-300/40"
            aria-label="刷新"
            @click="refreshActive"
          >
            <ArtSvgIcon icon="ri:refresh-line" :class="{ 'animate-spin': refreshing }" />
          </button>
          <ElButton
            v-if="activeTab === 'chapters'"
            type="primary"
            v-ripple
            @click="chapterTabRef?.openCreate()"
          >
            新增章节
          </ElButton>
          <template v-else-if="activeTab === 'review'">
          <ElButton v-ripple @click="reviewTabRef?.scan()">重新扫描</ElButton>
          <ElButton
            type="primary"
            plain
            v-ripple
            :disabled="!reviewTabRef?.hasItems"
            @click="reviewTabRef?.confirmAll()"
          >
            全部确认
          </ElButton>
          </template>
        </div>
      </div>
      <ElTabs v-model="activeTab" class="compose-tabs">
        <ElTabPane label="谱书章节" name="chapters">
          <ChapterListTab
            v-if="genealogyId"
            ref="chapterTabRef"
            :genealogy-id="genealogyId"
          />
        </ElTabPane>
        <ElTabPane label="世系规整" name="lineage">
          <LineageReviewTab
            v-if="genealogyId"
            ref="lineageTabRef"
            :genealogy-id="genealogyId"
          />
        </ElTabPane>
        <ElTabPane label="初审检查" name="review">
          <InitialReviewTab
            v-if="genealogyId"
            ref="reviewTabRef"
            :genealogy-id="genealogyId"
          />
        </ElTabPane>
      </ElTabs>
    </ElCard>
  </div>
</template>

<script setup lang="ts">
  import { useRoute } from 'vue-router'
  import { useGenealogyContext } from '@/hooks/core/useGenealogyContext'
  import { useGenealogyStore } from '@/store/modules/genealogy'
  import StageFlowActions from '@/components/business/stage-flow-actions/index.vue'
  import ChapterListTab from './modules/chapter-list-tab.vue'
  import LineageReviewTab from './modules/lineage-review-tab.vue'
  import InitialReviewTab from './modules/initial-review-tab.vue'

  defineOptions({ name: 'GenealogyCompose' })

  useGenealogyContext()

  const route = useRoute()
  const genealogyStore = useGenealogyStore()
  const tabs = [
    { name: 'chapters', label: '谱书章节' },
    { name: 'lineage', label: '世系规整' },
    { name: 'review', label: '初审检查' }
  ] as const

  const activeTab = ref<(typeof tabs)[number]['name']>('chapters')
  const refreshing = ref(false)
  const chapterTabRef = ref<{ openCreate: () => void; load: () => Promise<void> }>()
  const lineageTabRef = ref<{ load: () => Promise<void> }>()
  const reviewTabRef = ref<{
    scan: () => Promise<void>
    confirmAll: () => void
    hasItems: boolean
  }>()

  const refreshActive = async () => {
    refreshing.value = true
    try {
      if (activeTab.value === 'chapters') await chapterTabRef.value?.load()
      else if (activeTab.value === 'lineage') await lineageTabRef.value?.load()
      else await reviewTabRef.value?.scan()
    } finally {
      refreshing.value = false
    }
  }
  const genealogyId = computed(() => Number(route.params.id) || 0)
  const isSimple = computed(() => genealogyStore.currentMode === 'simple')
</script>

<style scoped lang="scss">
  .compose-main {
    flex: 1;
    min-height: 0;
    display: flex;
    flex-direction: column;

    :deep(.el-card__body) {
      display: flex;
      flex-direction: column;
      height: 100%;
      min-height: 0;
      overflow: hidden;
      padding-top: 8px;
      padding-bottom: 12px;
    }
  }

  .compose-tab-bar {
    display: flex;
    flex-shrink: 0;
    flex-wrap: nowrap;
    align-items: center;
    margin-bottom: 12px;
    background: var(--el-bg-color);
    border-bottom: 2px solid var(--el-border-color-light);
  }

  .compose-tab-bar__nav {
    display: flex;
    flex: 1 1 auto;
    align-items: center;
    min-width: 0;
  }

  .compose-tab-bar__item {
    position: relative;
    height: var(--el-tabs-header-height, 40px);
    padding: 0 20px;
    border: none;
    background: transparent;
    color: var(--el-text-color-primary);
    font-size: var(--el-font-size-base);
    font-weight: 500;
    line-height: var(--el-tabs-header-height, 40px);
    cursor: pointer;

    &:first-child {
      padding-left: 0;
    }

    &:hover {
      color: var(--el-color-primary);
    }

    &.is-active {
      color: var(--el-color-primary);

      &::after {
        content: '';
        position: absolute;
        right: 0;
        bottom: -2px;
        left: 0;
        height: 2px;
        background: var(--el-color-primary);
      }
    }
  }

  .compose-tab-bar__actions {
    display: flex;
    flex-shrink: 0;
    align-items: center;
    gap: 8px;
    margin-left: 12px;
  }

  .compose-tabs {
    display: flex;
    flex: 1;
    flex-direction: column;
    min-height: 0;
    height: 100%;

    :deep(.el-tabs__header) {
      display: none;
    }

    :deep(.el-tabs__content) {
      flex: 1;
      min-height: 0;
      overflow: hidden;
    }

    :deep(.el-tab-pane) {
      height: 100%;
    }
  }
</style>
