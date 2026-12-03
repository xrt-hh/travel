import { createRouter, createWebHistory } from 'vue-router'

const routes = [
  {
    path: '/',
    name: 'recruit-list',
    component: () => import('../views/RecruitList.vue')
  },
  {
    path: '/recruits/:id',
    name: 'recruit-detail',
    component: () => import('../views/RecruitDetail.vue')
  },
  {
    path: '/login',
    name: 'login',
    component: () => import('../views/Login.vue')
  },
  {
    path: '/publish',
    name: 'publish',
    component: () => import('../views/RecruitPublish.vue'),
    meta: { requiresAuth: true }
  },
  {
    path: '/favorites',
    name: 'favorites',
    component: () => import('../views/Favorites.vue'),
    meta: { requiresAuth: true }
  },
  {
    path: '/my-recruits',
    name: 'my-recruits',
    component: () => import('../views/MyRecruits.vue'),
    meta: { requiresAuth: true }
  },
  {
    path: '/recruits/:id/applications',
    name: 'recruit-applications',
    component: () => import('../views/Applications.vue'),
    meta: { requiresAuth: true }
  },
  {
    path: '/my-applications',
    name: 'my-applications',
    component: () => import('../views/MyApplications.vue'),
    meta: { requiresAuth: true }
  },
  {
    path: '/trips/:tripId',
    name: 'trip-edit',
    component: () => import('../views/TripEdit.vue'),
    meta: { requiresAuth: true }
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

// 登录守卫：需登录页面未登录时跳登录页，并记录来源以便登录后回跳
router.beforeEach((to) => {
  if (to.meta.requiresAuth && !localStorage.getItem('token')) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }
  return true
})

export default router
