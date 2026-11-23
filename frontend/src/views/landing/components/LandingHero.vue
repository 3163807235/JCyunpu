<template>
  <section class="hero">
    <div class="hero-pattern">传</div>
    <div class="container">
      <div class="hero-inner">
        <div class="hero-content fade-in">
          <h1>
            {{ content.titleLine1 }}<br />
            <span class="accent">{{ content.titleAccent }}</span>
          </h1>
          <p class="hero-subtitle">{{ content.subtitle }}</p>
          <div class="hero-cta">
            <RouterLink class="btn btn-primary btn-lg" :to="{ name: 'Register' }">
              {{ content.primaryCta }}
            </RouterLink>
            <a class="btn btn-secondary btn-lg" :href="secondaryHref" @click.prevent="onSecondary">
              {{ content.secondaryCta }}
            </a>
          </div>
          <div class="hero-trust">
            <div v-for="item in content.trusts" :key="item" class="trust-item">
              <span class="check">
                <ArtSvgIcon icon="ri:check-line" class="text-[12px]" />
              </span>
              {{ item }}
            </div>
          </div>
        </div>

        <div class="hero-visual fade-in">
          <div class="hero-mockup">
            <div class="mockup-header">
              <span class="mockup-dot red" />
              <span class="mockup-dot yellow" />
              <span class="mockup-dot green" />
            </div>
            <div class="mockup-body">
              <div class="mockup-sidebar">
                <div class="mockup-sidebar-item active">族谱总览</div>
                <div class="mockup-sidebar-item">人物与世系</div>
                <div class="mockup-sidebar-item">修谱工作台</div>
                <div class="mockup-sidebar-item">资料档案</div>
                <div class="mockup-sidebar-item">设置与协作</div>
              </div>
              <div class="mockup-main">
                <div class="mockup-card">
                  <div class="mockup-card-title">修谱进度</div>
                  <div class="mockup-bar fill" />
                  <div class="mockup-bar" style="width: 40%" />
                  <div class="mockup-persons">
                    <div class="mockup-avatar" />
                    <div class="mockup-avatar" />
                    <div class="mockup-avatar" />
                    <div class="mockup-avatar" />
                    <div class="mockup-avatar" />
                  </div>
                </div>
                <div class="mockup-tree">
                  <div class="tree-node n1" />
                  <div class="tree-node n2" />
                  <div class="tree-node n3" />
                  <div class="tree-node n4" />
                  <div class="tree-node n5" />
                  <div class="tree-node n6" />
                  <div class="tree-node n7" />
                </div>
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>
  </section>
</template>

<script setup lang="ts">
  import { useRouter } from 'vue-router'
  import { hero as defaultHero } from '../copy'
  import { scrollToId } from '../composables/scrollToId'

  defineOptions({ name: 'LandingHero' })

  type HeroContent = {
    titleLine1: string
    titleAccent: string
    subtitle: string
    primaryCta: string
    secondaryCta: string
    secondaryHref?: string
    trusts: string[]
  }

  const props = defineProps<{ content?: HeroContent }>()

  const content = computed<HeroContent>(() => props.content ?? { ...defaultHero })
  const secondaryHref = computed(() => content.value.secondaryHref || '/features')

  const router = useRouter()
  const onSecondary = () => {
    const href = secondaryHref.value
    if (href.startsWith('#')) {
      scrollToId(href.slice(1))
      return
    }
    router.push(href)
  }
</script>
