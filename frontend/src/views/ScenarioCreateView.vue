<script setup>
import { nextTick, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import FieldInput from '../components/FieldInput.vue'
import { auth } from '../auth/session.js'
import { errorText } from '../auth/api.js'
import { budgetLabel } from '../budget/forms.js'
import { scenarioErrors, scenarioPayload } from '../scenario/forms.js'

const router = useRouter()
const budgets = ref([])
const loading = ref(false)
const saving = ref(false)
const loadError = ref('')
const errorMessage = ref('')
const errors = ref({})
const form = reactive({ name: '', description: '', budgetId: '' })
let requestVersion = 0

function resetState() {
  requestVersion += 1
  budgets.value = []
  loading.value = false
  saving.value = false
  loadError.value = ''
  errorMessage.value = ''
  errors.value = {}
  Object.assign(form, { name: '', description: '', budgetId: '' })
}

function returnToList() {
  if (saving.value) return
  resetState()
  router.push('/escenarios')
}

async function load() {
  resetState()
  const version = requestVersion
  loading.value = true
  try {
    const data = await auth.authorizedRequest('/api/budgets')
    if (version === requestVersion) budgets.value = data
  } catch (error) {
    if (version === requestVersion) loadError.value = errorText(error)
  } finally { if (version === requestVersion) loading.value = false }
}

async function save() {
  if (saving.value || loading.value || !budgets.value.length) return
  const version = requestVersion
  errors.value = scenarioErrors(form, true)
  errorMessage.value = ''
  if (Object.keys(errors.value).length) {
    await nextTick()
    if (version === requestVersion) document.querySelector('[aria-invalid="true"]')?.focus()
    return
  }
  saving.value = true
  try {
    const data = await auth.authorizedRequest('/api/scenarios', { method: 'POST', body: scenarioPayload(form, true) })
    if (version !== requestVersion) return
    await router.replace({ name: 'scenario-detail', params: { id: data.id }, query: { created: '1' } })
  } catch (error) {
    if (version !== requestVersion) return
    errorMessage.value = errorText(error)
    errors.value = error.fieldErrors ?? {}
    if (Object.hasOwn(errors.value, 'name')) errors.value.name = 'Introduce un nombre de hasta 150 caracteres.'
    if (error.code === 'BUDGET_NOT_FOUND') errors.value.budgetId = errorText(error)
  } finally { if (version === requestVersion) saving.value = false }
}

onMounted(load)
onBeforeUnmount(resetState)
</script>

<template>
  <section aria-labelledby="create-scenario-title">
    <div class="page-heading"><div><p class="eyebrow">Escenarios</p><h1 id="create-scenario-title">Nuevo escenario</h1></div></div>
    <p class="page-description">Elige el presupuesto y guarda el escenario. Después podrás añadir los ajustes y calcular el resultado.</p>
    <p v-if="loading" class="notice" role="status">Cargando presupuestos…</p>
    <p v-if="loadError" class="notice notice-error" role="alert">{{ loadError }}</p>
    <button v-if="loadError && !loading" type="button" class="button button-secondary" @click="load">Volver a cargar</button>
    <p v-if="!loading && !loadError && !budgets.length" class="notice">Necesitas un presupuesto para crear escenarios. Puedes crearlo desde Presupuestos en el menú.</p>
    <form v-if="!loading && budgets.length" class="panel edit-panel" novalidate :aria-busy="saving" @submit.prevent="save">
      <p v-if="errorMessage" class="notice notice-error" role="alert">{{ errorMessage }}</p>
      <fieldset :disabled="saving">
        <legend class="sr-only">Datos del escenario</legend>
        <div class="form-grid">
          <FieldInput id="scenario-name" v-model="form.name" label="Nombre" :maxlength="150" required :error="errors.name" />
          <div class="field">
            <label for="scenario-budget">Presupuesto base</label>
            <select id="scenario-budget" v-model="form.budgetId" required :aria-invalid="!!errors.budgetId" :aria-describedby="errors.budgetId ? 'scenario-budget-error' : undefined">
              <option value="">Selecciona un presupuesto</option><option v-for="budget in budgets" :key="budget.id" :value="String(budget.id)">{{ budgetLabel(budget) }}</option>
            </select>
            <p v-if="errors.budgetId" id="scenario-budget-error" class="field-error">{{ errors.budgetId }}</p>
          </div>
          <div class="field field-wide"><label for="scenario-description">Descripción (opcional)</label><textarea id="scenario-description" v-model="form.description" rows="3"></textarea></div>
        </div>
        <button type="submit" class="button button-primary" :disabled="saving">{{ saving ? 'Creando escenario…' : 'Crear escenario' }}</button>
      </fieldset>
    </form>
    <div class="page-actions"><button type="button" class="button button-secondary" :disabled="saving" @click="returnToList">Volver</button></div>
  </section>
</template>
