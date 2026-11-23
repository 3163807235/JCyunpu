<template>
  <section class="section features" id="features">
    <div class="container">
      <div class="section-header fade-in">
        <span class="section-tag">{{ content.tag }}</span>
        <h2 class="section-title">{{ content.title }}</h2>
        <p class="section-desc">{{ content.desc }}</p>
      </div>
      <div class="features-grid">
        <div v-for="item in content.items" :key="item.title" class="feature-card fade-in">
          <div class="feature-icon">
            <ArtSvgIcon :icon="item.icon" class="text-[26px]" />
          </div>
          <h3>{{ item.title }}</h3>
          <p>{{ item.desc }}</p>
          <RouterLink
            v-if="moreTo"
            class="feature-link"
            :to="moreTo"
          >
            了解更多
          </RouterLink>
          <a v-else href="#features" class="feature-link" @click.prevent>了解更多</a>
        </div>
      </div>
    </div>
  </section>
</template>

<script setup lang="ts">
  import { featuresSection as defaultFeatures } from '../copy'

  defineOptions({ name: 'LandingFeatures' })

  type FeaturesContent = {
    tag: string
    title: string
    desc: string
    items: ReadonlyArray<{ icon: string; title: string; desc: string }>
  }

  const props = defineProps<{ content?: FeaturesContent; moreTo?: string }>()
  const content = computed(() => props.content ?? defaultFeatures)
</script>
