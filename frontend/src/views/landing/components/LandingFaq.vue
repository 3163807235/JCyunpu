<template>
  <section class="section faq" id="faq">
    <div class="container">
      <div class="section-header fade-in">
        <span class="section-tag">{{ content.tag }}</span>
        <h2 class="section-title">{{ content.title }}</h2>
        <p class="section-desc">{{ content.desc }}</p>
      </div>
      <div class="faq-container">
        <div
          v-for="(item, index) in content.items"
          :key="item.q"
          class="faq-item fade-in"
          :class="{ active: activeIndex === index }"
        >
          <div class="faq-question" @click="toggle(index)">
            <span>{{ item.q }}</span>
            <span class="faq-toggle" />
          </div>
          <div class="faq-answer">
            <p>{{ item.a }}</p>
          </div>
        </div>
      </div>
    </div>
  </section>
</template>

<script setup lang="ts">
  import { faqSection as defaultFaq } from '../copy'

  defineOptions({ name: 'LandingFaq' })

  type FaqContent = {
    tag: string
    title: string
    desc: string
    items: ReadonlyArray<{ q: string; a: string }>
  }

  const props = defineProps<{ content?: FaqContent }>()
  const content = computed(() => props.content ?? defaultFaq)

  const activeIndex = ref(0)

  const toggle = (index: number) => {
    activeIndex.value = activeIndex.value === index ? -1 : index
  }
</script>
