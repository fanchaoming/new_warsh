import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '../stores/auth'

const routes = [
  { path: '/', redirect: '/services' },
  { path: '/login', component: () => import('../views/LoginView.vue') },
  { path: '/services', component: () => import('../views/CustomerServicesView.vue') },
  { path: '/profile', component: () => import('../views/ProfileView.vue') },
  { path: '/notices', component: () => import('../views/NoticeListView.vue') },
  { path: '/my-orders', component: () => import('../views/CustomerOrdersView.vue') },
  { path: '/orders/:id', component: () => import('../views/OrderDetailView.vue') },
  { path: '/admin/dashboard', component: () => import('../views/AdminDashboardView.vue') },
  { path: '/admin/notices', component: () => import('../views/AdminNoticesView.vue') },
  { path: '/admin/users', component: () => import('../views/AdminUsersView.vue') },
  { path: '/admin/orders', component: () => import('../views/AdminOrdersView.vue') },
  { path: '/admin/orders/:id', component: () => import('../views/OrderDetailView.vue') },
  { path: '/admin/services', component: () => import('../views/AdminServicesView.vue') }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

router.beforeEach((to, from, next) => {
  const auth = useAuthStore()
  if (to.path !== '/login' && !auth.token) {
    return next('/login')
  }

  if (to.path.startsWith('/admin') && auth.user?.role !== 'admin') {
    return next('/services')
  }

  next()
})

export default router
