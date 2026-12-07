<template>
  <section class="section pricing" id="pricing">
    <div class="container">
      <div class="section-header fade-in">
        <span class="section-tag">{{ content.tag }}</span>
        <h2 class="section-title">{{ content.title }}</h2>
        <p class="section-desc">{{ content.desc }}</p>
      </div>
      <div class="pricing-grid">
        <div
          v-for="plan in displayPlans"
          :key="plan.id"
          class="pricing-card fade-in"
          :class="{ featured: plan.featured }"
        >
          <div v-if="plan.badge" class="pricing-badge">{{ plan.badge }}</div>
          <div class="pricing-name">{{ plan.name }}</div>
          <div class="pricing-desc">{{ plan.desc }}</div>
          <div class="pricing-price">
            <div class="pricing-amount">
              {{ plan.amount }}<span v-if="plan.unit" class="unit">{{ plan.unit }}</span>
            </div>
            <div class="pricing-period">{{ plan.period }}</div>
          </div>
          <ul class="pricing-features">
            <li v-for="f in plan.features" :key="f.text" :class="{ disabled: f.disabled }">
              {{ f.text }}
            </li>
          </ul>
          <RouterLink class="btn" :class="plan.ctaClass" :to="{ name: 'Register' }">
            {{ plan.cta }}
          </RouterLink>
        </div>
      </div>
      <p class="pricing-note fade-in">{{ content.note }}</p>
    </div>
  </section>
</template>

<script setup lang="ts">
  import { fetchPublicPlans } from '@/api/explore'
  import { findPublicPlan, formatPlanPrice } from '@/utils/catalog-price'
  import { pricingSection as defaultPricing } from '../copy'

  defineOptions({ name: 'LandingPricing' })

  type PricingContent = typeof defaultPricing
  type PricingPlan = PricingContent['plans'][number]

  const props = defineProps<{ content?: PricingContent }>()
  const content = computed(() => props.content ?? defaultPricing)
  const livePlans = ref<Api.Subscription.PlanOption[]>([])

  const displayPlans = computed(() => {
    return content.value.plans.map((plan) => mergeLivePrice(plan))
  })

  function mergeLivePrice(plan: PricingPlan): PricingPlan {
    const live = findPublicPlan(livePlans.value, plan.id)
    if (!live) return plan
    const priced = formatPlanPrice(live.price, live.durationDays || 365)
    return {
      ...plan,
      name: live.name || plan.name,
      amount: priced.amount,
      unit: priced.unit || plan.unit,
      period: priced.period || plan.period
    }
  }

  onMounted(async () => {
    try {
      livePlans.value = (await fetchPublicPlans()) || []
    } catch {
      livePlans.value = []
    }
  })
</script>
