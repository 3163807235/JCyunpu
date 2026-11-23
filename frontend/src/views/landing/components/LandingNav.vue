<template>
  <nav class="navbar" :style="navStyle">
    <div class="container">
      <div class="nav-inner">
        <RouterLink class="logo" to="/" @click="menuOpen = false">
          <img class="logo-icon" :src="brandLogo" alt="" />
          {{ brand.name }}
        </RouterLink>
        <ul class="nav-menu">
          <li v-for="link in nav.links" :key="link.label">
            <a
              :href="linkHref(link)"
              :class="{ active: isActive(link) }"
              :target="openInNewTab(link) ? '_blank' : undefined"
              :rel="openInNewTab(link) ? 'noopener noreferrer' : undefined"
              @click.prevent="go(link)"
            >
              {{ link.label }}
            </a>
          </li>
        </ul>
        <div class="nav-actions">
          <template v-if="isLogin">
            <ElDropdown trigger="click" placement="bottom-end" @command="onUserCommand">
              <button type="button" class="nav-avatar-btn" :aria-label="displayName">
                <img class="nav-avatar" :src="avatarSrc" :alt="displayName" />
              </button>
              <template #dropdown>
                <ElDropdownMenu>
                  <ElDropdownItem disabled>
                    <span class="nav-user-name">{{ displayName }}</span>
                  </ElDropdownItem>
                  <ElDropdownItem divided command="console">{{ nav.enterApp }}</ElDropdownItem>
                  <ElDropdownItem divided command="logout">{{ nav.logout }}</ElDropdownItem>
                </ElDropdownMenu>
              </template>
            </ElDropdown>
          </template>
          <template v-else>
            <RouterLink class="btn btn-ghost" :to="{ name: 'Login' }">{{ nav.login }}</RouterLink>
            <RouterLink class="btn btn-primary" :to="{ name: 'Register' }">{{
              nav.trial
            }}</RouterLink>
          </template>
        </div>
        <button
          type="button"
          class="mobile-menu-btn"
          :aria-expanded="menuOpen"
          aria-label="打开菜单"
          @click="menuOpen = !menuOpen"
        >
          <ArtSvgIcon :icon="menuOpen ? 'ri:close-line' : 'ri:menu-line'" class="text-[24px]" />
        </button>
      </div>
      <div v-show="menuOpen" class="mobile-drawer">
        <a
          v-for="link in nav.links"
          :key="`m-${link.label}`"
          :href="linkHref(link)"
          :class="{ active: isActive(link) }"
          :target="openInNewTab(link) ? '_blank' : undefined"
          :rel="openInNewTab(link) ? 'noopener noreferrer' : undefined"
          @click.prevent="go(link, true)"
        >
          {{ link.label }}
        </a>
        <template v-if="isLogin">
          <div class="mobile-user">
            <img class="nav-avatar" :src="avatarSrc" :alt="displayName" />
            <span>{{ displayName }}</span>
          </div>
          <a href="#" @click.prevent="goConsole(true)">{{ nav.enterApp }}</a>
          <a href="#" @click.prevent="logout(true)">{{ nav.logout }}</a>
        </template>
        <template v-else>
          <RouterLink :to="{ name: 'Login' }" @click="menuOpen = false">{{ nav.login }}</RouterLink>
          <RouterLink class="btn btn-primary" :to="{ name: 'Register' }" @click="menuOpen = false">
            {{ nav.trial }}
          </RouterLink>
        </template>
      </div>
    </div>
  </nav>
</template>

<script setup lang="ts">
  import { useRoute, useRouter } from 'vue-router'
  import { ElMessageBox } from 'element-plus'
  import brandLogo from '@imgs/svg/JCyunpu_logo.svg'
  import defaultAvatar from '@imgs/user/avatar.webp'
  import { brand, nav } from '../copy'
  import { scrollToId } from '../composables/scrollToId'
  import { useUserStore } from '@/store/modules/user'
  import { HOME_PAGE_PATH } from '@/router'
  import { useCommon } from '@/hooks/core/useCommon'

  defineOptions({ name: 'LandingNav' })

  type NavLink = { label: string; to?: string; href?: string; newTab?: boolean }

  const route = useRoute()
  const router = useRouter()
  const userStore = useUserStore()
  const { homePath } = useCommon()
  /** 0=贴顶全透明，1=滚过一段距离后全白底；抽屉打开时强制 1 */
  const navProgress = ref(0)
  const menuOpen = ref(false)
  /** 约滚过一屏 Hero 的一小段后才完全变白，避免「一下子跳变」 */
  const NAV_FADE_DISTANCE = 160

  const navStyle = computed(() => ({
    '--nav-solid': String(menuOpen.value ? 1 : navProgress.value)
  }))

  const { isLogin, getUserInfo } = storeToRefs(userStore)

  const displayName = computed(
    () =>
      getUserInfo.value.nickName ||
      getUserInfo.value.userName ||
      getUserInfo.value.phone ||
      '已登录用户'
  )

  const avatarSrc = computed(() => getUserInfo.value.avatar || defaultAvatar)

  const consolePath = computed(() => homePath.value || HOME_PAGE_PATH)

  /** Hash 模式须用 resolve，否则 `/explore` 会落到无 hash 的首页 */
  const appHref = (path: string) => router.resolve(path).href

  const linkHref = (link: NavLink) => {
    if (link.to) return appHref(link.to)
    return link.href || '#'
  }

  /** 当前是否已在该链接对应页（寻根含子详情） */
  const isActive = (link: NavLink) => {
    if (!link.to) return false
    if (link.to === '/explore')
      return route.path === '/explore' || route.path.startsWith('/explore/')
    return route.path === link.to
  }

  const openInNewTab = (link: NavLink) => Boolean(link.newTab && link.to && !isActive(link))

  const go = async (link: NavLink, close = false) => {
    if (close) menuOpen.value = false

    if (openInNewTab(link) && link.to) {
      window.open(appHref(link.to), '_blank', 'noopener,noreferrer')
      return
    }

    if (link.to) {
      if (isActive(link)) {
        window.scrollTo({ top: 0, behavior: 'smooth' })
        return
      }
      await router.push(link.to)
      window.scrollTo({ top: 0, behavior: 'smooth' })
      return
    }
    const href = link.href || ''
    if (href.startsWith('mailto:') || href.startsWith('http')) {
      window.location.href = href
      return
    }
    if (href.startsWith('/#')) {
      const id = href.slice(2)
      if (route.path === '/') {
        scrollToId(id)
      } else {
        await router.push({ path: '/', hash: `#${id}` })
      }
      return
    }
    if (href.startsWith('#')) {
      const id = href.slice(1)
      if (route.path === '/') scrollToId(id || 'top')
      else await router.push({ path: '/', hash: href })
    }
  }

  const goConsole = async (close = false) => {
    if (close) menuOpen.value = false
    await router.push(consolePath.value)
  }

  const logout = async (close = false) => {
    if (close) menuOpen.value = false
    try {
      await ElMessageBox.confirm('确定退出当前账号吗？', '提示', {
        confirmButtonText: '退出',
        cancelButtonText: '取消',
        type: 'warning'
      })
      userStore.logOut()
    } catch {
      /* 取消 */
    }
  }

  const onUserCommand = (command: string | number) => {
    if (command === 'console') goConsole()
    else if (command === 'logout') logout()
  }

  const onScroll = () => {
    const y = Math.max(0, window.scrollY)
    navProgress.value = Math.min(1, y / NAV_FADE_DISTANCE)
  }

  onMounted(() => {
    onScroll()
    window.addEventListener('scroll', onScroll, { passive: true })
  })

  onUnmounted(() => {
    window.removeEventListener('scroll', onScroll)
  })

  watch(
    () => route.fullPath,
    () => {
      menuOpen.value = false
      nextTick(onScroll)
    }
  )
</script>

<style scoped>
  .nav-avatar-btn {
    display: inline-flex;
    padding: 0;
    border: none;
    background: transparent;
    cursor: pointer;
    border-radius: 50%;
  }

  .nav-avatar {
    width: 36px;
    height: 36px;
    border-radius: 50%;
    object-fit: cover;
    border: 2px solid rgba(139, 37, 0, 0.18);
    display: block;
  }

  .nav-avatar-btn:hover .nav-avatar {
    border-color: var(--color-primary, #8b2500);
  }

  .nav-user-name {
    font-size: 13px;
    color: var(--color-text-secondary, #4a4a4a);
    max-width: 160px;
    overflow: hidden;
    text-overflow: ellipsis;
  }

  .mobile-drawer {
    display: flex;
    flex-direction: column;
    gap: 14px;
    padding: 8px 0 20px;
  }

  .mobile-drawer a {
    color: var(--color-text-secondary);
    font-size: 15px;
  }

  .mobile-drawer a.active {
    color: var(--color-primary);
    font-weight: 500;
  }

  .mobile-user {
    display: flex;
    align-items: center;
    gap: 10px;
    padding: 4px 0;
    font-size: 15px;
    color: var(--color-text);
    font-weight: 500;
  }

  @media (width >= 769px) {
    .mobile-drawer {
      display: none !important;
    }
  }
</style>
