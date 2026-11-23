<!-- 寻根 · 公开发现列表 · 产品 §1.8 / 官网 §2.3 -->
<template>
  <LandingShell page-title="寻根 · 公开族谱 - 家传云谱">
    <section class="page-hero fade-in">
      <div class="container">
        <h1>公开族谱，寻根问祖</h1>
        <p>仅展示家族主动设为全网公开的谱牒；在世人物已脱敏。无需登录即可浏览。</p>
      </div>
    </section>

    <section class="section explore-body">
      <div class="container">
        <div class="explore-search">
          <div class="explore-search__field grow">
            <label>关键词</label>
            <ElInput
              v-model="keyword"
              clearable
              placeholder="谱名 / 姓氏 / 堂号 / 始祖"
              @keyup.enter="search"
            />
          </div>
          <div class="explore-search__field surname">
            <label>姓氏</label>
            <ElInput v-model="surname" clearable placeholder="如：陈" @keyup.enter="search" />
          </div>
          <ElButton type="primary" size="large" :loading="loading" @click="search">
            <ArtSvgIcon icon="ri:search-line" class="mr-1" />
            检索
          </ElButton>
        </div>

        <ElAlert
          v-if="error"
          type="error"
          :closable="false"
          :title="error"
          class="mb-4!"
          show-icon
        />

        <div v-loading="loading" class="explore-results">
          <ElEmpty
            v-if="!loading && !records.length"
            description="暂无公开族谱，或检索无匹配结果"
          />
          <div v-else class="explore-grid">
            <RouterLink
              v-for="item in records"
              :key="item.id"
              :to="{ name: 'ExploreDetail', params: { id: item.id } }"
              class="explore-card"
            >
              <h2>{{ item.name }}</h2>
              <p class="meta"> {{ item.surname || '—' }}氏 · {{ item.hallName || '堂号未填' }} </p>
              <p class="ancestor">始祖：{{ item.ancestor || '—' }}</p>
              <div class="foot">
                <span>公开人物 {{ item.publicPersonCount }} 人</span>
                <span class="link">
                  只读浏览
                  <ArtSvgIcon icon="ri:arrow-right-s-line" />
                </span>
              </div>
            </RouterLink>
          </div>

          <div v-if="total > size" class="explore-pager">
            <ElPagination
              v-model:current-page="current"
              :page-size="size"
              :total="total"
              layout="prev, pager, next"
              background
              @current-change="load"
            />
          </div>
        </div>
      </div>
    </section>
  </LandingShell>
</template>

<script setup lang="ts">
  import LandingShell from '@/views/landing/components/LandingShell.vue'
  import { fetchPublicGenealogies } from '@/api/explore'

  defineOptions({ name: 'ExploreList' })

  const keyword = ref('')
  const surname = ref('')
  const loading = ref(false)
  const error = ref('')
  const records = ref<Api.Explore.Card[]>([])
  const current = ref(1)
  const size = ref(12)
  const total = ref(0)

  const load = async () => {
    loading.value = true
    error.value = ''
    try {
      const res = await fetchPublicGenealogies({
        current: current.value,
        size: size.value,
        keyword: keyword.value.trim() || undefined,
        surname: surname.value.trim() || undefined
      })
      records.value = res.records || []
      total.value = res.total || 0
      current.value = res.current || current.value
    } catch (e: any) {
      error.value = e?.message || '检索失败，请稍后重试'
      records.value = []
      total.value = 0
    } finally {
      loading.value = false
    }
  }

  const search = () => {
    current.value = 1
    load()
  }

  onMounted(load)
</script>
