<!--
  兼容深链 /subscription?tab=xxx：进入后打开弹窗并回到工作台
  主入口为顶栏弹窗（mittBus openSubscription）
-->
<template>
  <div class="app-page flex-cc min-h-40 text-sm text-g-500">正在打开会员订阅中心…</div>
</template>

<script setup lang="ts">
  import { mittBus } from '@/utils/sys'

  defineOptions({ name: 'AppSubscription' })

  const route = useRoute()
  const router = useRouter()

  onMounted(() => {
    const tab = route.query.tab as string | undefined
    const orderNo = route.query.orderNo as string | undefined
    if (orderNo) {
      try {
        sessionStorage.setItem('pay_return_order', orderNo)
      } catch {
        /* ignore */
      }
    }
    // 支付回跳带 orderNo 时默认打开「我的订单」
    mittBus.emit('openSubscription', tab || (orderNo ? 'orders' : undefined))
    router.replace('/console')
  })
</script>
