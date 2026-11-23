<template>
  <section class="section values" id="values">
    <div class="container">
      <div class="section-header fade-in">
        <span class="section-tag">{{ content.tag }}</span>
        <h2 class="section-title">{{ content.title }}</h2>
        <p class="section-desc">{{ content.desc }}</p>
      </div>
      <div class="values-grid">
        <div v-for="item in content.items" :key="item.title" class="value-card fade-in">
          <div class="value-icon">
            <ArtSvgIcon :icon="item.icon" class="text-[32px]" />
          </div>
          <h3>{{ item.title }}</h3>
          <p>{{ item.desc }}</p>
        </div>
      </div>
    </div>
  </section>
</template>

<script setup lang="ts">
  import { valuesSection as defaultValues } from '../copy'

  defineOptions({ name: 'LandingValues' })

  type ValuesContent = {
    tag: string
    title: string
    desc: string
    items: ReadonlyArray<{ icon: string; title: string; desc: string }>
  }

  const props = defineProps<{ content?: ValuesContent }>()
  const content = computed(() => props.content ?? defaultValues)
</script>
