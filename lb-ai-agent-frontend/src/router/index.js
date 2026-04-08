import { createRouter, createWebHistory } from 'vue-router'

const routes = [
  {
    path: '/',
    name: 'Home',
    component: () => import('../views/Home.vue'),
    meta: {
      title: '首页 - AI超级智能体应用平台',
      description: 'AI超级智能体应用平台满足您的各种AI对话需求'
    }
  },
  {
    path: '/chatIndex',
    name: 'chatIndex',
    component: () => import('../views/ChatIndex.vue'),
    meta: {
      title: 'AI超级智能体应用平台',
      description: '帮你解答各种问题，提供帮助建议'
    }
  },
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

// 全局导航守卫，设置文档标题
router.beforeEach((to, from, next) => {
  // 设置页面标题
  if (to.meta.title) {
    document.title = to.meta.title
  }
  next()
})

export default router 