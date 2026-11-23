<!-- 首页寻根轻量入口 · 官网 §2.3；同页路由跳转 -->
<template>
  <section class="explore-strip fade-in" aria-labelledby="explore-strip-title">
    <div class="container">
      <div class="explore-strip-inner">
        <div class="explore-strip-copy">
          <span class="section-tag">{{ content.tag }}</span>
          <h2 id="explore-strip-title" class="explore-strip-title">{{ content.title }}</h2>
          <p class="explore-strip-desc">{{ content.desc }}</p>
        </div>
        <RouterLink class="btn btn-secondary" :to="{ name: 'Explore' }">
          {{ content.cta }}
          <ArtSvgIcon icon="ri:arrow-right-line" class="ml-1 text-[16px]" />
        </RouterLink>
      </div>
    </div>
  </section>
</template>

<script setup lang="ts">
  import { exploreStrip as defaultStrip } from '../copy'

  defineOptions({ name: 'LandingExploreStrip' })

  type StripContent = {
    tag: string
    title: string
    desc: string
    cta: string
  }

  const props = defineProps<{ content?: StripContent }>()
  const content = computed(() => props.content ?? defaultStrip)
</script>
