<!-- 购买续费 · v3.1.6 §3.4 页面 13 Tab2；确认支付走弹窗 -->
<template>
  <div v-loading="loading" class="py-2">
    <h3 class="text-base font-medium mb-3">套餐对比</h3>
    <ElRow :gutter="16" class="mb-6">
      <ElCol v-for="plan in plans" :key="plan.planType" :xs="24" :sm="8">
        <div
          class="art-card border p-4 mb-4 h-full flex flex-col cursor-pointer transition-colors"
          :class="
            selectedPlan === plan.planType && !selectedPackId
              ? 'border-theme ring-1 ring-theme/30'
              : 'border-g-200 hover:border-theme/50'
          "
          @click="onSelectPlan(plan)"
        >
          <div class="flex-cb">
            <h4 class="text-lg font-medium">{{ plan.name }}</h4>
            <ElTag v-if="plan.planType === currentPlanType" size="small" type="success"
              >当前</ElTag
            >
          </div>
          <p class="mt-2 text-2xl font-semibold text-theme">
            <template v-if="plan.price === 0">免费</template>
            <template v-else>¥{{ plan.price }}<span class="text-sm font-normal">/年</span></template>
          </p>
          <ul class="mt-3 space-y-1 text-sm text-g-600 flex-1">
            <li v-for="(f, i) in plan.features" :key="i">· {{ f }}</li>
          </ul>
          <ElButton
            class="mt-4"
            type="primary"
            plain
            :disabled="plan.planType === 'trial'"
            @click.stop="openCheckoutPlan(plan)"
          >
            {{ plan.planType === 'trial' ? '试用不可购买' : '购买 / 续费' }}
          </ElButton>
        </div>
      </ElCol>
    </ElRow>

    <h3 class="text-base font-medium mb-3">扩容包</h3>
    <ElAlert
      v-if="!packs.length"
      class="mb-4!"
      type="info"
      :closable="false"
      title="试用或过期状态下不可购买扩容包；请先升级/续费基础或专业套餐。"
    />
    <div v-else class="flex flex-wrap gap-3 mb-2">
      <div
        v-for="pack in packs"
        :key="pack.id"
        class="art-card border border-g-200 px-4 py-3 min-w-45 cursor-pointer hover:border-theme/50"
        :class="selectedPackId === pack.id ? 'border-theme ring-1 ring-theme/30' : ''"
        @click="openCheckoutPack(pack)"
      >
        <p class="font-medium">{{ pack.name }}</p>
        <p class="mt-1 text-theme">¥{{ pack.amount }}</p>
        <ElButton class="mt-3" type="primary" plain size="small" @click.stop="openCheckoutPack(pack)">
          购买
        </ElButton>
      </div>
    </div>

    <ElDialog
      v-model="payVisible"
      :title="waitingPay ? '支付宝扫码支付' : '确认支付'"
      :width="waitingPay ? '440px' : '520px'"
      align-center
      append-to-body
      destroy-on-close
      :close-on-click-modal="!waitingPay"
      @closed="onPayDialogClosed"
    >
      <!-- 订单确认 · 产品 §3.4 页面 13 Tab2 -->
      <template v-if="!waitingPay">
        <div class="rounded-lg bg-g-50 px-4 py-3 mb-4">
          <div class="flex items-start justify-between gap-3">
            <div class="min-w-0">
              <p class="text-base font-medium text-g-900 truncate">{{ checkoutLabel }}</p>
              <p class="mt-1 text-xs text-g-500">{{ checkoutTypeLabel }}</p>
            </div>
            <p class="shrink-0 text-xl font-semibold text-theme">¥{{ payAmount }}</p>
          </div>
          <ul v-if="checkoutHighlights.length" class="mt-3 space-y-1 text-sm text-g-600">
            <li v-for="(line, i) in checkoutHighlights" :key="i">· {{ line }}</li>
          </ul>
        </div>

        <ElDescriptions :column="1" border size="small" class="mb-4">
          <ElDescriptionsItem label="当前套餐">
            {{ currentPlanName }}
            <span v-if="currentExpireAt" class="text-g-500">（至 {{ currentExpireAt }}）</span>
          </ElDescriptionsItem>
          <ElDescriptionsItem label="支付后">
            {{ afterPayHint }}
          </ElDescriptionsItem>
          <ElDescriptionsItem v-if="checkoutKind === 'plan'" label="计费周期">
            {{ billingCycleLabel }}
          </ElDescriptionsItem>
        </ElDescriptions>

        <div class="mb-4">
          <p class="text-sm text-g-700 mb-2">支付方式</p>
          <ElRadioGroup v-model="paymentMethod">
            <ElRadioButton value="alipay">支付宝</ElRadioButton>
            <ElRadioButton value="wechat">微信支付</ElRadioButton>
          </ElRadioGroup>
        </div>

        <ElCheckbox
          v-if="checkoutKind === 'plan'"
          v-model="autoRenew"
          class="mb-3"
        >
          开启自动续费（优先续费保障）
        </ElCheckbox>

        <div class="flex items-center justify-between text-sm mb-2">
          <span class="text-g-600">应付金额</span>
          <span class="text-lg font-semibold text-theme">¥{{ payAmount }}</span>
        </div>
        <p class="text-xs text-g-500">
          关闭 Mock 后将在弹窗内展示支付宝官方付款码；请用手机支付宝扫码，到账后自动关闭。
        </p>
      </template>

      <!-- 合规：iframe 嵌入支付宝 page.pay 前置二维码页，不自绘账号密码 -->
      <div v-else class="py-2 text-center">
        <p class="text-base font-semibold text-theme mb-1">¥{{ payAmount }}</p>
        <p class="text-sm text-g-700 mb-1">请使用手机支付宝扫一扫付款</p>
        <p class="text-xs text-g-500 mb-3">订单号 {{ pendingOrderNo }}</p>
        <div
          v-if="payQrUrl"
          class="mx-auto mb-3 overflow-hidden rounded border border-g-200 bg-white"
          style="width: 220px; height: 220px"
        >
          <iframe
            :src="payQrUrl"
            title="支付宝付款二维码"
            width="220"
            height="220"
            class="block border-0"
            scrolling="no"
          />
        </div>
        <p v-else class="text-sm text-danger mb-3">付款码加载失败，请使用下方收银台</p>
        <p class="text-xs text-g-500 mb-3">支付成功后将自动确认到账，请勿关闭弹窗</p>
        <div class="flex flex-wrap justify-center gap-2">
          <ElButton type="primary" plain :loading="paying" @click="() => pollOnce(true)">
            我已完成支付
          </ElButton>
          <ElButton v-if="payFormHtml" @click="openFullCashier">打开支付宝收银台</ElButton>
        </div>
      </div>

      <template #footer>
        <template v-if="!waitingPay">
          <ElButton @click="payVisible = false">取消</ElButton>
          <ElButton type="primary" :disabled="!canPay" :loading="paying" v-ripple @click="onPay">
            确认支付 ¥{{ payAmount }}
          </ElButton>
        </template>
        <ElButton v-else @click="cancelWaiting">稍后在订单中查看</ElButton>
      </template>
    </ElDialog>
  </div>
</template>

<script setup lang="ts">
  import { ElMessage } from 'element-plus'
  import {
    fetchExpandPacks,
    fetchOrderDetail,
    fetchPurchaseExpand,
    fetchPurchasePlan,
    fetchSubscriptionPlans,
    fetchSubscriptionSummary
  } from '@/api/subscription'

  defineOptions({ name: 'SubscriptionPurchaseTab' })

  const emit = defineEmits<{ paid: [] }>()

  const loading = ref(false)
  const paying = ref(false)
  const payVisible = ref(false)
  const waitingPay = ref(false)
  const pendingOrderNo = ref('')
  const payQrUrl = ref('')
  const payFormHtml = ref('')
  let pollTimer: ReturnType<typeof setInterval> | null = null
  const plans = ref<Api.Subscription.PlanOption[]>([])
  const packs = ref<Api.Subscription.ExpandPack[]>([])
  const summary = ref<Api.Subscription.Summary | null>(null)
  const currentPlanType = ref<Api.Subscription.PlanType>('trial')
  const selectedPlan = ref<Api.Subscription.PlanType | null>('basic')
  const selectedPackId = ref<string | null>(null)
  const checkoutKind = ref<'plan' | 'pack' | null>(null)
  const paymentMethod = ref<Api.Subscription.PaymentMethod>('alipay')
  const autoRenew = ref(false)

  const selectedPack = computed(() => packs.value.find((p) => p.id === selectedPackId.value))
  const selectedPlanOption = computed(() =>
    plans.value.find((p) => p.planType === selectedPlan.value)
  )
  const checkoutLabel = computed(() => {
    if (checkoutKind.value === 'pack' && selectedPack.value) return selectedPack.value.name
    if (checkoutKind.value === 'plan' && selectedPlanOption.value) return selectedPlanOption.value.name
    return '请选择套餐或扩容包'
  })
  const payAmount = computed(() => {
    if (checkoutKind.value === 'pack' && selectedPack.value) return selectedPack.value.amount
    if (checkoutKind.value === 'plan' && selectedPlanOption.value) return selectedPlanOption.value.price
    return 0
  })
  const canPay = computed(() => {
    if (checkoutKind.value === 'pack') return !!selectedPack.value
    if (checkoutKind.value === 'plan') {
      return !!selectedPlan.value && selectedPlan.value !== 'trial' && !!selectedPlanOption.value
    }
    return false
  })

  const currentPlanName = computed(() => summary.value?.planName || '—')
  const currentExpireAt = computed(() => summary.value?.expireAt || '')

  const checkoutTypeLabel = computed(() => {
    if (checkoutKind.value === 'pack' && selectedPack.value) {
      return selectedPack.value.productType === 'person_expand' ? '人物扩容包' : '存储扩容包'
    }
    if (checkoutKind.value === 'plan' && selectedPlanOption.value) {
      if (currentPlanType.value === selectedPlanOption.value.planType) return '套餐续费'
      if (currentPlanType.value === 'trial') return '开通套餐'
      return '套餐升级 / 更换'
    }
    return ''
  })

  const billingCycleLabel = computed(() => {
    const days = selectedPlanOption.value?.durationDays
    if (!days) return '—'
    if (days % 365 === 0) return `${days / 365} 年`
    if (days % 30 === 0) return `${days / 30} 个月`
    return `${days} 天`
  })

  const checkoutHighlights = computed(() => {
    if (checkoutKind.value === 'plan' && selectedPlanOption.value) {
      const p = selectedPlanOption.value
      const lines = [
        `人物额度 ${p.personQuota} 人`,
        `存储 ${formatStorage(p.storageQuotaMb)}`,
        `协作上限 ${p.maxCollaborators} 人`
      ]
      if (p.features?.length) {
        lines.push(...p.features.slice(0, 3))
      }
      return lines
    }
    if (checkoutKind.value === 'pack' && selectedPack.value) {
      const pack = selectedPack.value
      if (pack.personAdd > 0) return [`人物额度 +${pack.personAdd}`]
      if (pack.storageAddMb > 0) return [`存储额度 +${formatStorage(pack.storageAddMb)}`]
    }
    return [] as string[]
  })

  const afterPayHint = computed(() => {
    if (checkoutKind.value === 'pack' && selectedPack.value) {
      const pack = selectedPack.value
      if (pack.personAdd > 0) {
        return `人物额度立即增加 ${pack.personAdd}，不影响有效期`
      }
      if (pack.storageAddMb > 0) {
        return `存储额度立即增加 ${formatStorage(pack.storageAddMb)}，不影响有效期`
      }
      return '额度即时到账'
    }
    if (checkoutKind.value === 'plan' && selectedPlanOption.value) {
      const days = selectedPlanOption.value.durationDays || 365
      const base =
        summary.value?.status === 'expired' || !summary.value?.expireAt
          ? new Date()
          : new Date(summary.value.expireAt)
      // 未过期且同档续费：在现有到期日上顺延；过期/试用开通：自今日起算
      const from =
        summary.value?.status !== 'expired' &&
        currentPlanType.value === selectedPlanOption.value.planType &&
        summary.value?.expireAt
          ? new Date(summary.value.expireAt)
          : base
      const end = new Date(from.getTime() + days * 86400000)
      const endText = formatDate(end)
      if (currentPlanType.value === selectedPlanOption.value.planType) {
        return `续费成功后有效期至 ${endText}`
      }
      return `生效套餐「${selectedPlanOption.value.name}」，有效期至 ${endText}`
    }
    return '—'
  })

  function formatStorage(mb: number) {
    if (mb >= 1024) {
      const gb = mb / 1024
      return Number.isInteger(gb) ? `${gb}GB` : `${gb.toFixed(1)}GB`
    }
    return `${mb}MB`
  }

  function formatDate(d: Date) {
    const y = d.getFullYear()
    const m = String(d.getMonth() + 1).padStart(2, '0')
    const day = String(d.getDate()).padStart(2, '0')
    return `${y}-${m}-${day}`
  }

  const onSelectPlan = (plan: Api.Subscription.PlanOption) => {
    if (plan.planType === 'trial') return
    selectedPlan.value = plan.planType
    selectedPackId.value = null
  }

  const openCheckoutPlan = (plan: Api.Subscription.PlanOption) => {
    if (plan.planType === 'trial') return
    selectedPlan.value = plan.planType
    selectedPackId.value = null
    checkoutKind.value = 'plan'
    paymentMethod.value = 'alipay'
    autoRenew.value = false
    waitingPay.value = false
    payVisible.value = true
  }

  const openCheckoutPack = (pack: Api.Subscription.ExpandPack) => {
    selectedPackId.value = pack.id
    selectedPlan.value = null
    checkoutKind.value = 'pack'
    paymentMethod.value = 'alipay'
    autoRenew.value = false
    waitingPay.value = false
    payVisible.value = true
  }

  const stopPoll = () => {
    if (pollTimer) {
      clearInterval(pollTimer)
      pollTimer = null
    }
  }

  const onPayDialogClosed = () => {
    stopPoll()
    checkoutKind.value = null
    waitingPay.value = false
    pendingOrderNo.value = ''
    payQrUrl.value = ''
    payFormHtml.value = ''
  }

  const cancelWaiting = () => {
    stopPoll()
    payVisible.value = false
  }

  /** 完整收银台兜底：同页跳转，付完由 return_url 回站 */
  function openFullCashier() {
    const html = payFormHtml.value
    if (!html) return
    try {
      sessionStorage.setItem('pay_return_order', pendingOrderNo.value)
    } catch {
      /* ignore */
    }
    const box = document.createElement('div')
    box.style.display = 'none'
    box.innerHTML = html
    document.body.appendChild(box)
    const form = box.querySelector('form')
    if (form) {
      form.removeAttribute('target')
      form.submit()
    } else {
      ElMessage.error('支付宝收银台表单无效')
      box.remove()
    }
  }

  async function onPaidSuccess(msg: string) {
    stopPoll()
    waitingPay.value = false
    payVisible.value = false
    payQrUrl.value = ''
    payFormHtml.value = ''
    ElMessage.success(msg)
    emit('paid')
    await load()
  }

  async function pollOnce(manual = false) {
    if (!pendingOrderNo.value) return
    if (manual) paying.value = true
    try {
      const order = await fetchOrderDetail(pendingOrderNo.value)
      if (order.paymentStatus === 1) {
        await onPaidSuccess(
          checkoutKind.value === 'pack' ? '扩容包购买成功，额度已增加' : '支付成功，套餐已生效'
        )
      } else if (order.paymentStatus === 4) {
        stopPoll()
        ElMessage.warning('订单已超时，请重新下单')
        waitingPay.value = false
      } else if (manual) {
        ElMessage.info('尚未确认到账，请稍后再试')
      }
    } catch (e: any) {
      if (manual) ElMessage.error(e?.message || '查询订单失败')
    } finally {
      if (manual) paying.value = false
    }
  }

  function startPoll(orderNo: string) {
    pendingOrderNo.value = orderNo
    waitingPay.value = true
    stopPoll()
    pollTimer = setInterval(() => {
      void pollOnce(false)
    }, 2500)
  }

  const load = async () => {
    loading.value = true
    try {
      const [planList, packList, summaryData] = await Promise.all([
        fetchSubscriptionPlans(),
        fetchExpandPacks(),
        fetchSubscriptionSummary()
      ])
      plans.value = planList
      packs.value = packList
      summary.value = summaryData
      currentPlanType.value = summaryData.planType
      if (summaryData.status === 'expired') {
        selectedPlan.value = summaryData.planType === 'trial' ? 'basic' : summaryData.planType
      }
    } catch (e: any) {
      ElMessage.error(e?.message || '加载失败')
    } finally {
      loading.value = false
    }
  }

  const onPay = async () => {
    if (!canPay.value) return
    paying.value = true
    try {
      let order: Api.Subscription.OrderItem | null = null
      if (checkoutKind.value === 'pack' && selectedPackId.value) {
        order = await fetchPurchaseExpand({
          packId: selectedPackId.value,
          paymentMethod: paymentMethod.value
        })
      } else if (checkoutKind.value === 'plan' && selectedPlan.value && selectedPlan.value !== 'trial') {
        order = await fetchPurchasePlan({
          planType: selectedPlan.value,
          paymentMethod: paymentMethod.value,
          autoRenew: autoRenew.value
        })
      }
      if (!order) return

      if (order.paymentStatus === 1 || order.mockPaid) {
        await onPaidSuccess(
          checkoutKind.value === 'pack' ? '扩容包购买成功，额度已增加' : '支付成功，套餐已生效'
        )
        return
      }

      if (order.payQrUrl || order.payFormHtml) {
        payQrUrl.value = order.payQrUrl || ''
        payFormHtml.value = order.payFormHtml || ''
        startPoll(order.orderNo)
        // 无前置码时直接走完整收银台（仍为支付宝官方页）
        if (!order.payQrUrl && order.payFormHtml) {
          openFullCashier()
        }
        return
      }

      ElMessage.warning('订单已创建，等待支付。请稍后在「我的订单」查看')
      payVisible.value = false
    } catch (e: any) {
      ElMessage.error(e?.message || '支付失败')
    } finally {
      paying.value = false
    }
  }

  onMounted(load)
  onBeforeUnmount(stopPoll)
  defineExpose({ reload: load })
</script>
