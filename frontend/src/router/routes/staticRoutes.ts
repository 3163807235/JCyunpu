import { AppRouteRecordRaw } from '@/utils/router'

/**
 * 静态路由配置（不需要权限就能访问的路由）
 *
 * 属性说明：
 * isHideTab: true 表示不在标签页中显示
 *
 * 注意事项：
 * 1、path、name 不要和动态路由冲突，否则会导致路由冲突无法访问
 * 2、静态路由不管是否登录都可以访问
 */
export const staticRoutes: AppRouteRecordRaw[] = [
  {
    path: '/',
    name: 'Landing',
    component: () => import('@views/landing/index.vue'),
    meta: { title: '家传云谱', isHideTab: true }
  },
  {
    path: '/home-revamp',
    redirect: '/'
  },
  {
    path: '/features',
    name: 'LandingFeatures',
    component: () => import('@views/landing/features/index.vue'),
    meta: { title: '产品功能', isHideTab: true }
  },
  {
    path: '/pricing',
    name: 'LandingPricing',
    component: () => import('@views/landing/pricing/index.vue'),
    meta: { title: '定价方案', isHideTab: true }
  },
  {
    path: '/about',
    name: 'LandingAbout',
    component: () => import('@views/landing/about/index.vue'),
    meta: { title: '关于我们', isHideTab: true }
  },
  {
    path: '/auth/login',
    name: 'Login',
    component: () => import('@views/auth/login/index.vue'),
    meta: { title: 'menus.login.title', isHideTab: true }
  },
  {
    path: '/auth/register',
    name: 'Register',
    component: () => import('@views/auth/register/index.vue'),
    meta: { title: 'menus.register.title', isHideTab: true }
  },
  {
    path: '/auth/forget-password',
    name: 'ForgetPassword',
    component: () => import('@views/auth/forget-password/index.vue'),
    meta: { title: 'menus.forgetPassword.title', isHideTab: true }
  },
  {
    path: '/403',
    name: 'Exception403',
    component: () => import('@views/exception/403/index.vue'),
    meta: { title: '403', isHideTab: true }
  },
  {
    path: '/500',
    name: 'Exception500',
    component: () => import('@views/exception/500/index.vue'),
    meta: { title: '500', isHideTab: true }
  },
  {
    path: '/outside',
    component: () => import('@views/index/index.vue'),
    name: 'Outside',
    meta: { title: 'menus.outside.title' },
    children: [
      // iframe 内嵌页面
      {
        path: '/outside/iframe/:path',
        name: 'Iframe',
        component: () => import('@/views/outside/Iframe.vue'),
        meta: { title: 'iframe' }
      }
    ]
  },
  {
    path: '/s/:token',
    name: 'SharePublic',
    component: () => import('@views/share/index.vue'),
    meta: { title: '族内只读浏览', isHideTab: true }
  },
  {
    path: '/explore',
    name: 'Explore',
    component: () => import('@views/explore/index.vue'),
    meta: { title: '寻根 · 公开族谱', isHideTab: true }
  },
  {
    path: '/explore/:id',
    name: 'ExploreDetail',
    component: () => import('@views/explore/detail.vue'),
    meta: { title: '公开族谱', isHideTab: true }
  },
  {
    path: '/:pathMatch(.*)*',
    name: 'Exception404',
    component: () => import('@views/exception/404/index.vue'),
    meta: { title: '404', isHideTab: true }
  }
]
