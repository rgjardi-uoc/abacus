<script setup>
import { nextTick, onMounted, reactive, ref } from 'vue'
import { auth } from '../auth/session.js'
import { errorText } from '../auth/api.js'
import { profileErrors, roleLabel } from '../auth/validation.js'

const users = ref([])
const loading = ref(true)
const saving = ref(false)
const errorMessage = ref('')
const successMessage = ref('')
const selectedId = ref(null)
const errors = ref({})
const form = reactive({ fullName: '', email: '', role: 'RRHH', active: true, username: null })
const editHeading = ref(null)

async function loadUsers() {
  loading.value = true
  errorMessage.value = ''
  try { users.value = await auth.authorizedRequest('/api/admin/users') }
  catch (error) { errorMessage.value = errorText(error) }
  finally { loading.value = false }
}

async function edit(user) {
  selectedId.value = user.id
  Object.assign(form, { fullName: user.fullName, email: user.email, role: user.role, active: user.active, username: user.username })
  errors.value = {}
  errorMessage.value = ''
  successMessage.value = ''
  await nextTick()
  editHeading.value?.focus()
}

function cancelEdit() {
  selectedId.value = null
  errors.value = {}
  errorMessage.value = ''
}

async function save() {
  if (saving.value) return
  errors.value = profileErrors(form)
  errorMessage.value = ''
  successMessage.value = ''
  if (Object.keys(errors.value).length) {
    await nextTick()
    document.querySelector('[aria-invalid="true"]')?.focus()
    return
  }
  saving.value = true
  try {
    const updated = await auth.authorizedRequest(`/api/admin/users/${selectedId.value}`, {
      method: 'PUT',
      body: { fullName: form.fullName.trim(), email: form.email.trim().toLowerCase(), role: form.role, active: form.active },
    })
    users.value = users.value.map((user) => user.id === updated.id ? updated : user)
    auth.updateUser(updated)
    selectedId.value = null
    successMessage.value = 'Los cambios de la cuenta se han guardado.'
  } catch (error) {
    errorMessage.value = errorText(error)
    errors.value = error.fieldErrors ?? {}
    if (error.code === 'EMAIL_ALREADY_EXISTS') errors.value.email = errorText(error)
  } finally { saving.value = false }
}

onMounted(loadUsers)
</script>

<template>
  <section aria-labelledby="users-title">
    <p class="eyebrow">Administración</p>
    <h1 id="users-title">Usuarios</h1>
    <p class="page-description">Gestiona las cuentas y sus permisos de acceso.</p>
    <p v-if="successMessage" class="notice notice-success" role="status">{{ successMessage }}</p>
    <p v-if="errorMessage" class="notice notice-error" role="alert">{{ errorMessage }}</p>

    <section v-if="selectedId !== null" class="panel edit-panel" aria-labelledby="edit-title">
      <h2 id="edit-title" ref="editHeading" tabindex="-1">Editar cuenta</h2>
      <form novalidate :aria-busy="saving" @submit.prevent="save">
        <fieldset :disabled="saving">
          <legend class="sr-only">Datos de la cuenta</legend>
          <div class="form-grid">
            <div class="field">
              <label for="edit-name">Nombre y apellidos</label>
              <input id="edit-name" v-model="form.fullName" autocomplete="name" maxlength="120" required
                :aria-invalid="!!errors.fullName" :aria-describedby="errors.fullName ? 'edit-name-error' : undefined" />
              <p v-if="errors.fullName" id="edit-name-error" class="field-error">{{ errors.fullName }}</p>
            </div>
            <div class="field">
              <label for="edit-email">Correo electrónico</label>
              <input id="edit-email" v-model="form.email" type="email" autocomplete="email" maxlength="180" required
                :aria-invalid="!!errors.email" :aria-describedby="errors.email ? 'edit-email-error' : undefined" />
              <p v-if="errors.email" id="edit-email-error" class="field-error">{{ errors.email }}</p>
            </div>
            <div v-if="form.username" class="field">
              <label for="edit-username">Usuario</label>
              <input id="edit-username" :value="form.username" readonly aria-describedby="username-help" />
              <p id="username-help" class="field-help">El nombre de usuario no se modifica desde esta pantalla.</p>
            </div>
            <div class="field">
              <label for="edit-role">Perfil</label>
              <select id="edit-role" v-model="form.role"><option value="RRHH">Recursos Humanos</option><option value="ADMIN">Administrador</option></select>
            </div>
            <div class="field checkbox-field">
              <label for="edit-active"><input id="edit-active" v-model="form.active" type="checkbox" /> Cuenta activa</label>
              <p class="field-help">Los cambios de perfil y las desactivaciones cierran las sesiones abiertas de esta cuenta.</p>
            </div>
          </div>
          <div class="form-actions">
            <button type="submit" class="button button-primary" :disabled="saving">{{ saving ? 'Guardando…' : 'Guardar cambios' }}</button>
            <button type="button" class="button button-secondary" :disabled="saving" @click="cancelEdit">Cancelar</button>
          </div>
        </fieldset>
      </form>
    </section>

    <div class="panel table-panel" :aria-busy="loading">
      <p v-if="loading" class="table-message" role="status">Cargando usuarios…</p>
      <template v-else-if="users.length">
        <div class="table-scroll" tabindex="0" role="region" aria-label="Listado de usuarios">
          <table>
            <caption class="sr-only">Cuentas de usuario y permisos de acceso</caption>
            <thead><tr><th scope="col">Nombre</th><th scope="col">Correo electrónico</th><th scope="col">Perfil</th><th scope="col">Estado</th><th scope="col"><span class="sr-only">Acciones</span></th></tr></thead>
            <tbody><tr v-for="user in users" :key="user.id">
              <td class="user-name">{{ user.fullName }}<span v-if="user.id === auth.state.user?.id" class="self-label">Tu cuenta</span></td>
              <td>{{ user.email }}</td><td>{{ roleLabel(user.role) }}</td>
              <td><span class="status-badge" :class="{ inactive: !user.active }">{{ user.active ? 'Activa' : 'Inactiva' }}</span></td>
              <td><button class="button button-small button-secondary" :disabled="saving" :aria-label="`Editar a ${user.fullName}`" @click="edit(user)">Editar</button></td>
            </tr></tbody>
          </table>
        </div>
      </template>
      <p v-else class="table-message">{{ errorMessage ? 'No se ha podido cargar el listado.' : 'Todavía no hay usuarios para mostrar.' }}</p>
    </div>
    <button v-if="!loading && errorMessage && selectedId === null" class="button button-secondary retry-button" @click="loadUsers">Volver a cargar</button>
  </section>
</template>
