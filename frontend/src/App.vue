<script setup>
import { ref, watch } from 'vue'
import { RouterLink, RouterView, useRoute, useRouter } from 'vue-router'
import { auth } from './auth/session.js'

const route = useRoute()
const router = useRouter()
const signingOut = ref(false)

watch(() => auth.state.accessToken, (token) => {
  if (!token && route.meta.requiresAuth) router.replace({ name: 'login' })
})

async function logout() {
  signingOut.value = true
  await auth.logout()
  signingOut.value = false
  await router.replace({ name: 'login' })
}
</script>

<template>
  <div class="workspace">
    <header class="app-header">
      <span class="brand">ABACUS</span>
      <div v-if="auth.state.user" class="header-account">
        <span>{{ auth.state.user.fullName }}</span>
        <button class="button button-header" :disabled="signingOut" @click="logout">
          {{ signingOut ? 'Cerrando sesión…' : 'Cerrar sesión' }}
        </button>
      </div>
    </header>

    <div v-if="auth.state.user && route.meta.requiresAuth" class="app-layout">
      <nav class="sidebar" aria-label="Navegación principal">
        <RouterLink to="/" exact-active-class="is-active">Inicio</RouterLink>
        <RouterLink to="/empleados" :class="{ 'is-active': route.path.startsWith('/empleados') }">Empleados</RouterLink>
        <RouterLink to="/departamentos" :class="{ 'is-active': route.path.startsWith('/departamentos') }">Departamentos</RouterLink>
        <RouterLink to="/presupuestos" :class="{ 'is-active': route.path.startsWith('/presupuestos') }">Presupuestos</RouterLink>
        <RouterLink to="/escenarios" :class="{ 'is-active': route.path.startsWith('/escenarios') }">Escenarios</RouterLink>
        <RouterLink to="/comparador" active-class="is-active">Comparador</RouterLink>
        <RouterLink v-if="auth.state.user.role === 'ADMIN'" to="/administracion/usuarios"
          :class="{ 'is-active': route.path.startsWith('/administracion/usuarios') }">Administración</RouterLink>
        <RouterLink v-if="auth.state.user.role === 'ADMIN'" to="/administracion/costes" active-class="is-active">Configuración de costes</RouterLink>
      </nav>
      <main id="main-content" class="main-content"><RouterView /></main>
    </div>
    <main v-else id="main-content" class="auth-main"><RouterView /></main>
  </div>
</template>
