<template>
  <section class="section cta-section" id="cta">
    <div class="container">
      <div class="cta-inner fade-in">
        <h2>{{ content.title }}</h2>
        <p v-html="ctaDescHtml" />
        <RouterLink class="btn btn-primary btn-lg" :to="{ name: 'Register' }">
          {{ content.button }}
        </RouterLink>
        <p class="cta-trust">{{ content.trust }}</p>
      </div>
    </div>
  </section>
</template>

<script setup lang="ts">
  import { ctaSection as defaultCta } from '../copy'

  defineOptions({ name: 'LandingCta' })

  type CtaContent = {
    title: string
    desc: string
    button: string
    trust: string
  }

  const props = defineProps<{ content?: CtaContent }>()
  const content = computed(() => props.content ?? defaultCta)
  const ctaDescHtml = computed(() => content.value.desc.replace(/\n/g, '<br>'))
</script>
