<script setup>
import { nextTick, onBeforeUnmount, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import FieldInput from '../components/FieldInput.vue'
import { auth } from '../auth/session.js'
import { errorText } from '../auth/api.js'
import { profileErrors } from '../auth/validation.js'

const route = useRoute()
const router = useRouter()
const user = ref(null)
const loading = ref(true)
const saving = ref(false)
const loadFailed = ref(false)
const errors = ref({})
const errorMessage = ref('')
const successMessage = ref('')
const emptyForm = () => ({ fullName: '', email: '', role: 'RRHH', active: true, username: null })
const form = reactive(emptyForm())
let requestVersion = 0

function resetState() {
  requestVersion += 1
  user.value = null
  loading.value = false
  saving.value = false
  loadFailed.value = false
  errors.value = {}
  errorMessage.value = ''
  successMessage.value = ''
  Object.assign(form, emptyForm())
}

function populate(data) {
  user.value = data
  Object.assign(form, { fullName: data.fullName, email: data.email, role: data.role, active: data.active, username: data.username })
}

async function load() {
  resetState()
  const version = requestVersion
  const id = String(route.params.id)
  loading.value = true
  try {
    const users = await auth.authorizedRequest('/api/admin/users')
    if (version !== requestVersion) return
    const selected = users.find((item) => String(item.id) === id)
    if (selected) populate(selected)
    else errorMessage.value = 'No se ha encontrado el usuario. Vuelve al listado y comprueba la cuenta.'
  } catch (error) {
    if (version === requestVersion) {
      errorMessage.value = errorText(error)
      loadFailed.value = true
    }
  } finally { if (version === requestVersion) loading.value = false }
}

function returnToList() {
  if (saving.value) return
  resetState()
  router.push('/administracion/usuarios')
}

async function save() {
  if (saving.value || !user.value) return
  errors.value = profileErrors(form)
  errorMessage.value = ''
  successMessage.value = ''
  if (Object.keys(errors.value).length) {
    await nextTick()
    document.querySelector('[aria-invalid="true"]')?.focus()
    return
  }
  saving.value = true
  const version = requestVersion
  const id = user.value.id
  try {
    const updated = await auth.authorizedRequest(`/api/admin/users/${id}`, {
      method: 'PUT',
      body: { fullName: form.fullName.trim(), email: form.email.trim().toLowerCase(), role: form.role, active: form.active },
    })
    auth.updateUser(updated)
    if (version !== requestVersion) return
    populate(updated)
    successMessage.value = 'Los cambios de la cuenta se han guardado.'
  } catch (error) {
    if (version !== requestVersion) return
    errorMessage.value = errorText(error)
    errors.value = error.fieldErrors ?? {}
    if (error.code === 'EMAIL_ALREADY_EXISTS') errors.value.email = errorText(error)
  } finally { if (version === requestVersion) saving.value = false }
}

watch(() => route.params.id, load, { immediate: true })
onBeforeUnmount(resetState)
</script>

<template>
  <section aria-labelledby="user-title">
    <p class="eyebrow">Administración</p>
    <h1 id="user-title">Editar usuario</h1>
    <p class="page-description">Actualiza los datos de la cuenta y sus permisos de acceso.</p>
    <p v-if="loading" class="notice" role="status">Cargando usuario…</p>
    <p v-if="errorMessage" class="notice notice-error" role="alert">{{ errorMessage }}</p>
    <p v-if="successMessage" class="notice notice-success" role="status">{{ successMessage }}</p>
    <button v-if="loadFailed" type="button" class="button button-secondary retry-button" @click="load">Volver a cargar</button>
    <form v-else-if="!loading && user" class="panel edit-panel" novalidate :aria-busy="saving" @submit.prevent="save">
      <fieldset :disabled="saving">
        <legend class="sr-only">Datos de la cuenta</legend>
        <div class="form-grid">
          <FieldInput id="edit-name" v-model="form.fullName" label="Nombre y apellidos" autocomplete="name" :maxlength="120" required :error="errors.fullName" />
          <FieldInput id="edit-email" v-model="form.email" label="Correo electrónico" type="email" autocomplete="email" :maxlength="180" required :error="errors.email" />
          <div v-if="form.username" class="field">
            <label for="edit-username">Usuario</label>
            <input id="edit-username" :value="form.username" readonly aria-describedby="username-help" />
            <p id="username-help" class="field-help">El nombre de usuario no se modifica desde esta pantalla.</p>
          </div>
          <div class="field">
            <label for="edit-role">Perfil</label>
            <select id="edit-role" v-model="form.role" :aria-invalid="!!errors.role" :aria-describedby="errors.role ? 'edit-role-error' : undefined">
              <option value="RRHH">Recursos Humanos</option><option value="ADMIN">Administrador</option>
            </select>
            <p v-if="errors.role" id="edit-role-error" class="field-error">{{ errors.role }}</p>
          </div>
          <div class="field checkbox-field">
            <label for="edit-active"><input id="edit-active" v-model="form.active" type="checkbox" /> Cuenta activa</label>
            <p class="field-help">Los cambios de perfil y las desactivaciones cierran las sesiones abiertas de esta cuenta.</p>
          </div>
        </div>
        <div class="form-actions">
          <button type="submit" class="button button-primary" :disabled="saving">{{ saving ? 'Guardando…' : 'Guardar cambios' }}</button>
        </div>
      </fieldset>
    </form>
    <div class="page-actions">
      <button type="button" class="button button-secondary" :disabled="saving" @click="returnToList">Volver</button>
    </div>
  </section>
</template>
