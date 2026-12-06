<script setup>
import { nextTick, onMounted, reactive, ref } from 'vue'
import FieldInput from '../components/FieldInput.vue'
import { auth } from '../auth/session.js'
import { errorText } from '../auth/api.js'
import { departmentErrors } from '../workforce/forms.js'

const departments = ref([])
const loading = ref(true)
const saving = ref(false)
const editorOpen = ref(false)
const selectedId = ref(null)
const errors = ref({})
const errorMessage = ref('')
const successMessage = ref('')
const editHeading = ref(null)
const form = reactive({ code: '', name: '', active: true })

async function load() {
  loading.value = true
  errorMessage.value = ''
  try { departments.value = await auth.authorizedRequest('/api/workforce/departments') }
  catch (error) { errorMessage.value = errorText(error) }
  finally { loading.value = false }
}

async function openEditor(department = null) {
  if (loading.value || saving.value) return
  selectedId.value = department?.id ?? null
  Object.assign(form, department ? { code: department.code, name: department.name, active: department.active } : { code: '', name: '', active: true })
  editorOpen.value = true
  errors.value = {}
  errorMessage.value = ''
  successMessage.value = ''
  await nextTick()
  editHeading.value?.focus()
}

function cancel() {
  editorOpen.value = false
  errorMessage.value = ''
  errors.value = {}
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
  try {
    const body = { code: form.code.trim().toUpperCase(), name: form.name.trim(), ...(selectedId.value !== null ? { active: form.active } : {}) }
    const department = await auth.authorizedRequest(selectedId.value !== null ? `/api/workforce/departments/${selectedId.value}` : '/api/workforce/departments', {
      method: selectedId.value !== null ? 'PUT' : 'POST', body,
    })
    departments.value = selectedId.value !== null
      ? departments.value.map((item) => item.id === department.id ? department : item)
      : [...departments.value, department]
    successMessage.value = selectedId.value !== null ? 'Los cambios del departamento se han guardado.' : 'El departamento se ha creado correctamente.'
    editorOpen.value = false
  } catch (error) {
    errorMessage.value = errorText(error)
    errors.value = error.fieldErrors ?? {}
    if (error.code === 'DEPARTMENT_CODE_EXISTS') errors.value.code = errorText(error)
    if (error.code === 'DEPARTMENT_NAME_EXISTS') errors.value.name = errorText(error)
  } finally { saving.value = false }
}

onMounted(load)
</script>

<template>
  <section aria-labelledby="departments-title">
    <div class="page-heading">
      <div><p class="eyebrow">Personal</p><h1 id="departments-title">Departamentos</h1></div>
      <button class="button button-primary" :disabled="loading || saving" @click="openEditor()">Nuevo departamento</button>
    </div>
    <p class="page-description">Mantén las áreas de la empresa y consulta cuántas personas están activas en cada una a fecha de hoy.</p>
    <p v-if="errorMessage" class="notice notice-error" role="alert">{{ errorMessage }}</p>
    <p v-if="successMessage" class="notice notice-success" role="status">{{ successMessage }}</p>
    <section v-if="editorOpen" class="panel edit-panel" aria-labelledby="department-editor-title">
      <h2 id="department-editor-title" ref="editHeading" tabindex="-1">{{ selectedId !== null ? 'Editar departamento' : 'Nuevo departamento' }}</h2>
      <form novalidate :aria-busy="saving" @submit.prevent="save">
        <fieldset :disabled="saving">
          <legend class="sr-only">Datos del departamento</legend>
          <div class="form-grid">
            <FieldInput id="department-code" v-model="form.code" label="Código" :maxlength="20" required hint="El código se guarda en mayúsculas y debe ser único." :error="errors.code" />
            <FieldInput id="department-name" v-model="form.name" label="Nombre" :maxlength="120" required :error="errors.name" />
            <div v-if="selectedId !== null" class="field checkbox-field field-wide">
              <label for="department-active"><input id="department-active" v-model="form.active" type="checkbox" /> Departamento activo</label>
              <p class="field-help">Solo se puede desactivar si no tiene empleados activos a fecha de hoy. Las incorporaciones futuras no bloquean la desactivación.</p>
            </div>
          </div>
          <div class="form-actions">
            <button class="button button-primary" :disabled="saving">{{ saving ? 'Guardando…' : selectedId !== null ? 'Guardar cambios' : 'Crear departamento' }}</button>
            <button type="button" class="button button-secondary" :disabled="saving" @click="cancel">Cancelar</button>
          </div>
        </fieldset>
      </form>
    </section>
    <div class="panel table-panel" :aria-busy="loading">
      <p v-if="loading" class="table-message" role="status">Cargando departamentos…</p>
      <div v-else-if="departments.length" class="table-scroll" tabindex="0" role="region" aria-label="Listado de departamentos">
        <table>
          <caption class="sr-only">Departamentos y personas activas a fecha de hoy</caption>
          <thead><tr><th scope="col">Código</th><th scope="col">Departamento</th><th scope="col">Personas activas</th><th scope="col">Estado</th><th scope="col"><span class="sr-only">Acciones</span></th></tr></thead>
          <tbody><tr v-for="department in departments" :key="department.id">
            <td class="department-code">{{ department.code }}</td><td class="user-name">{{ department.name }}</td>
            <td>{{ department.activeEmployeeCount }}</td><td><span class="status-badge" :class="{ inactive: !department.active }">{{ department.active ? 'Activo' : 'Inactivo' }}</span></td>
            <td><button class="button button-small button-secondary" :disabled="loading || saving" :aria-label="`Editar departamento ${department.name}`" @click="openEditor(department)">Editar</button></td>
          </tr></tbody>
        </table>
      </div>
      <p v-else class="table-message">{{ errorMessage ? 'No se ha podido cargar el listado.' : 'Todavía no hay departamentos. Crea el primero para poder incorporar empleados.' }}</p>
    </div>
    <button v-if="errorMessage && !loading && !editorOpen" class="button button-secondary retry-button" @click="load">Volver a cargar</button>
  </section>
</template>
