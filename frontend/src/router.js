import { createRouter, createWebHistory } from 'vue-router'
import { auth } from './auth/session.js'
import { errorText } from './auth/api.js'
import LoginView from './views/LoginView.vue'
import RegisterView from './views/RegisterView.vue'
import HomeView from './views/HomeView.vue'
import UsersView from './views/UsersView.vue'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/acceso', name: 'login', component: LoginView, meta: { title: 'Iniciar sesión' } },
    { path: '/registro', name: 'register', component: RegisterView, meta: { title: 'Crear cuenta' } },
    { path: '/', name: 'home', component: HomeView, meta: { requiresAuth: true, title: 'Inicio' } },
    { path: '/administracion/usuarios', name: 'users', component: UsersView, meta: { requiresAuth: true, admin: true, title: 'Usuarios' } },
    { path: '/:pathMatch(.*)*', redirect: '/' },
  ],
  scrollBehavior: () => ({ top: 0 }),
})

router.beforeEach(async (to) => {
  await auth.initialize()
  if (to.meta.requiresAuth) {
    if (!auth.state.accessToken) return { name: 'login' }
    try { await auth.verify() }
    catch (error) {
      if (auth.state.accessToken) auth.clear(errorText(error))
      return { name: 'login' }
    }
    if (to.meta.admin && auth.state.user?.role !== 'ADMIN') {
      auth.state.notice = 'La administración de usuarios está reservada a los administradores.'
      return { name: 'home' }
    }
  } else if (auth.state.user) return { name: 'home' }
})

router.afterEach((to) => { document.title = `${to.meta.title ?? 'Inicio'} · Abacus` })
export default router
