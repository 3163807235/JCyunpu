<!-- 系统 logo · 家传云谱品牌标 -->
<template>
  <div class="flex-cc">
    <img
      :style="logoStyle"
      src="@imgs/svg/JCyunpu_logo.svg"
      alt="家传云谱"
      class="h-auto w-full object-contain"
    />
  </div>
</template>

<script setup lang="ts">
  defineOptions({ name: 'ArtLogo' })

  interface Props {
    /** logo 大小（宽度，高度按比例自适应） */
    size?: number | string
  }

  const props = withDefaults(defineProps<Props>(), {
    size: 36
  })

  const logoStyle = computed(() => ({ width: `${props.size}px` }))
</script>
