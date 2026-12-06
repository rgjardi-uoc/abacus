<script setup>
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { auth } from '../auth/session.js'
import { errorText } from '../auth/api.js'
import { roleLabel } from '../auth/validation.js'

const router = useRouter()
const users = ref([])
const loading = ref(true)
const errorMessage = ref('')
let requestVersion = 0

async function loadUsers() {
  const version = ++requestVersion
  loading.value = true
  errorMessage.value = ''
  users.value = []
  try {
    const data = await auth.authorizedRequest('/api/admin/users')
    if (version === requestVersion) users.value = data
  } catch (error) {
    if (version === requestVersion) errorMessage.value = errorText(error)
  } finally { if (version === requestVersion) loading.value = false }
}

function edit(user) {
  if (loading.value) return
  router.push({ name: 'user-detail', params: { id: user.id } })
}

onMounted(loadUsers)
onBeforeUnmount(() => {
  requestVersion += 1
  users.value = []
  errorMessage.value = ''
  loading.value = false
})
</script>

<template>
  <section aria-labelledby="users-title">
    <p class="eyebrow">Administración</p>
    <h1 id="users-title">Usuarios</h1>
    <p class="page-description">Gestiona las cuentas y sus permisos de acceso.</p>
    <p v-if="errorMessage" class="notice notice-error" role="alert">{{ errorMessage }}</p>

    <div class="panel table-panel" :aria-busy="loading">
      <p v-if="loading" class="table-message" role="status">Cargando usuarios…</p>
      <template v-else-if="users.length">
        <div class="table-scroll" tabindex="0" role="region" aria-label="Listado de usuarios">
          <table>
            <caption class="sr-only">Cuentas de usuario y permisos de acceso</caption>
            <thead><tr><th scope="col">Nombre</th><th scope="col">Correo electrónico</th><th scope="col">Perfil</th><th scope="col">Estado</th><th scope="col"><span class="sr-only">Acciones</span></th></tr></thead>
            <tbody><tr v-for="user in users" :key="user.id">
              <td class="user-name">{{ user.fullName }}</td>
              <td>{{ user.email }}</td><td>{{ roleLabel(user.role) }}</td>
              <td><span class="status-badge" :class="{ inactive: !user.active }">{{ user.active ? 'Activa' : 'Inactiva' }}</span></td>
              <td><button type="button" class="button button-small button-secondary" :disabled="loading" :aria-label="`Editar a ${user.fullName}`" @click="edit(user)">Editar</button></td>
            </tr></tbody>
          </table>
        </div>
      </template>
      <p v-else class="table-message">{{ errorMessage ? 'No se ha podido cargar el listado.' : 'Todavía no hay usuarios para mostrar.' }}</p>
    </div>
    <button v-if="!loading && errorMessage" type="button" class="button button-secondary retry-button" @click="loadUsers">Volver a cargar</button>
  </section>
</template>
