<template>
  <section class="section process" id="process">
    <div class="container">
      <div class="section-header fade-in">
        <span class="section-tag">{{ content.tag }}</span>
        <h2 class="section-title">{{ content.title }}</h2>
        <p class="section-desc">{{ content.desc }}</p>
      </div>
      <div class="process-flow fade-in">
        <div v-for="step in content.steps" :key="step.no" class="process-step">
          <div class="step-number">{{ step.no }}</div>
          <h4>{{ step.title }}</h4>
          <p>{{ step.desc }}</p>
        </div>
      </div>
      <div class="process-modes fade-in">
        <div v-for="mode in content.modes" :key="mode.strong" class="mode-badge">
          <strong>{{ mode.strong }}</strong>
          <span>{{ mode.text }}</span>
        </div>
      </div>
    </div>
  </section>
</template>

<script setup lang="ts">
  import { processSection as defaultProcess } from '../copy'

  defineOptions({ name: 'LandingSteps' })

  type ProcessContent = {
    tag: string
    title: string
    desc: string
    steps: ReadonlyArray<{ no: string; title: string; desc: string }>
    modes: ReadonlyArray<{ strong: string; text: string }>
  }

  const props = defineProps<{ content?: ProcessContent }>()
  const content = computed(() => props.content ?? defaultProcess)
</script>
