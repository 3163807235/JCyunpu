<template>
  <section class="section roadmap-section" id="roadmap">
    <div class="container fade-in">
      <div class="section-header" style="margin-bottom: 24px">
        <span class="section-tag">{{ roadmapSection.tag }}</span>
        <h2 class="section-title">{{ roadmapSection.title }}</h2>
      </div>
      <div class="roadmap-list">
        <span v-for="item in roadmapSection.items" :key="item" class="mode-badge">
          {{ item }}
        </span>
      </div>
    </div>
  </section>
</template>

<script setup lang="ts">
  import { roadmapSection } from '../copy'

  defineOptions({ name: 'LandingRoadmap' })
</script>
