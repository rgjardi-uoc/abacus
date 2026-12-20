<script setup>
import { computed, nextTick, onBeforeUnmount, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import FieldInput from '../components/FieldInput.vue'
import { auth } from '../auth/session.js'
import { errorText } from '../auth/api.js'
import { departmentErrors } from '../workforce/forms.js'

const route = useRoute()
const router = useRouter()
const editing = computed(() => route.params.id !== undefined)
const loading = ref(false)
const saving = ref(false)
const loadFailed = ref(false)
const errorMessage = ref('')
const successMessage = ref('')
const errors = ref({})
const emptyForm = () => ({ code: '', name: '', active: true })
const form = reactive(emptyForm())
let requestVersion = 0

function resetState() {
  requestVersion += 1
  loading.value = false
  saving.value = false
  loadFailed.value = false
  errorMessage.value = ''
  successMessage.value = ''
  errors.value = {}
  Object.assign(form, emptyForm())
}

function returnToList() {
  if (saving.value) return
  resetState()
  router.push('/departamentos')
}

function populate(data) {
  Object.assign(form, { code: data.code, name: data.name, active: data.active })
}

async function load() {
  resetState()
  const version = requestVersion
  if (!editing.value) return
  loading.value = true
  try {
    const data = await auth.authorizedRequest(`/api/workforce/departments/${route.params.id}`)
    if (version !== requestVersion) return
    populate(data)
    if (route.query.created === '1') successMessage.value = 'El departamento se ha creado correctamente.'
  } catch (error) {
    if (version !== requestVersion) return
    errorMessage.value = errorText(error)
    loadFailed.value = true
  } finally { if (version === requestVersion) loading.value = false }
}

async function save() {
  if (saving.value) return
  errors.value = departmentErrors(form)
  errorMessage.value = ''
  successMessage.value = ''
  if (Object.keys(errors.value).length) {
    await nextTick()
    document.querySelector('[aria-invalid="true"]')?.focus()
    return
  }
  saving.value = true
  const version = requestVersion
  const wasEditing = editing.value
  const departmentId = route.params.id
  try {
    const body = { code: form.code.trim().toUpperCase(), name: form.name.trim(), ...(wasEditing ? { active: form.active } : {}) }
    const data = await auth.authorizedRequest(wasEditing ? `/api/workforce/departments/${departmentId}` : '/api/workforce/departments', {
      method: wasEditing ? 'PUT' : 'POST', body,
    })
    if (version !== requestVersion) return
    if (wasEditing) {
      populate(data)
      successMessage.value = 'Los cambios del departamento se han guardado.'
    } else await router.replace({ name: 'department-detail', params: { id: data.id }, query: { created: '1' } })
  } catch (error) {
    if (version !== requestVersion) return
    errorMessage.value = errorText(error)
    errors.value = error.fieldErrors ?? {}
    if (error.code === 'DEPARTMENT_CODE_EXISTS') errors.value.code = errorText(error)
    if (error.code === 'DEPARTMENT_NAME_EXISTS') errors.value.name = errorText(error)
  } finally { if (version === requestVersion) saving.value = false }
}

watch(() => route.params.id, load, { immediate: true })
onBeforeUnmount(resetState)
</script>

<template>
  <section aria-labelledby="department-title">
    <div class="page-heading">
      <div><p class="eyebrow">Personal</p><h1 id="department-title">{{ editing ? 'Detalle del departamento' : 'Nuevo departamento' }}</h1></div>
    </div>
    <p class="page-description">Mantén los datos del departamento. La desactivación se comprueba según los empleados activos en la fecha actual.</p>
    <p v-if="loading" class="notice" role="status">Cargando departamento…</p>
    <p v-if="errorMessage" class="notice notice-error" role="alert">{{ errorMessage }}</p>
    <p v-if="successMessage" class="notice notice-success" role="status">{{ successMessage }}</p>
    <button v-if="loadFailed" class="button button-secondary" @click="load">Volver a cargar</button>
    <form v-else-if="!loading" class="panel edit-panel" novalidate :aria-busy="saving" @submit.prevent="save">
      <fieldset :disabled="saving">
        <legend class="sr-only">Datos del departamento</legend>
        <div class="form-grid">
          <FieldInput id="department-code" v-model="form.code" label="Código" :maxlength="20" required hint="El código se guarda en mayúsculas y debe ser único." :error="errors.code" />
          <FieldInput id="department-name" v-model="form.name" label="Nombre" :maxlength="120" required :error="errors.name" />
          <div v-if="editing" class="field checkbox-field field-wide">
            <label for="department-active"><input id="department-active" v-model="form.active" type="checkbox" /> Departamento activo</label>
            <p class="field-help">Solo se puede desactivar si no tiene empleados activos a fecha de hoy. Las incorporaciones futuras no bloquean la desactivación.</p>
          </div>
        </div>
        <button type="submit" class="button button-primary" :disabled="saving">{{ saving ? 'Guardando…' : editing ? 'Guardar cambios' : 'Crear departamento' }}</button>
      </fieldset>
    </form>
    <div class="page-actions"><button type="button" class="button button-secondary" :disabled="saving" @click="returnToList">Volver</button></div>
  </section>
</template>
