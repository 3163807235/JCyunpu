/** 官网/落地页价格映射 · 与运营商品配置 /api/public/plans 对齐 */

export type PublicPlan = {
  planType: string
  name: string
  price: number
  durationDays?: number
}

const LANDING_ID_MAP: Record<string, string> = {
  trial: 'trial',
  basic: 'basic',
  professional: 'pro',
  pro: 'professional'
}

export function planTypeFromLandingId(id: string) {
  if (id === 'pro') return 'professional'
  return id
}

export function landingIdFromPlanType(planType: string) {
  return LANDING_ID_MAP[planType] || planType
}

export function formatPlanPrice(price: number, durationDays = 365) {
  if (price === 0) return { amount: '免费', unit: '', period: '30 天体验期' }
  const unit = durationDays % 365 === 0 ? '/年' : durationDays % 30 === 0 ? '/月' : '天'
  const months = durationDays >= 30 ? Math.max(1, Math.round(durationDays / 30)) : 1
  const monthly = Math.round(price / months)
  return {
    amount: `¥${price}`,
    unit,
    period: unit === '/年' ? `约 ¥${monthly} / 月` : ''
  }
}

export function formatComparePrice(price: number, durationDays = 365) {
  if (price === 0) return '免费'
  if (durationDays % 365 === 0) return `¥${price}/年`
  if (durationDays % 30 === 0) return `¥${price}/月`
  return `¥${price}`
}

export function findPublicPlan(plans: PublicPlan[], landingOrType: string) {
  const type = planTypeFromLandingId(landingOrType)
  return plans.find((p) => p.planType === type || p.planType === landingOrType)
}
