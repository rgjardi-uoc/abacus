<script setup>
import { nextTick, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import FieldInput from '../components/FieldInput.vue'
import { auth } from '../auth/session.js'
import { errorText } from '../auth/api.js'
import { budgetErrors, budgetPayload } from '../budget/forms.js'
import { formatPercentage } from '../workforce/forms.js'

const router = useRouter()
const preparation = ref(null)
const loading = ref(true)
const saving = ref(false)
const preparationError = ref('')
const errorMessage = ref('')
const errors = ref({})
const form = reactive({ budgetYear: '', annualCostLimit: '', description: '' })
let requestVersion = 0

function resetState() {
  requestVersion += 1
  preparation.value = null
  loading.value = false
  saving.value = false
  preparationError.value = ''
  errorMessage.value = ''
  errors.value = {}
  Object.assign(form, { budgetYear: '', annualCostLimit: '', description: '' })
}

function returnToList() {
  if (saving.value) return
  resetState()
  router.push('/presupuestos')
}

async function loadPreparation() {
  resetState()
  const version = requestVersion
  loading.value = true
  try {
    const data = await auth.authorizedRequest('/api/budgets/preparation')
    if (version !== requestVersion) return
    preparation.value = data
    form.budgetYear = String(data.currentYear)
  } catch (error) {
    if (version === requestVersion) preparationError.value = errorText(error)
  } finally { if (version === requestVersion) loading.value = false }
}

async function save() {
  if (saving.value || loading.value || !preparation.value) return
  const version = requestVersion
  errors.value = budgetErrors(form)
  errorMessage.value = ''
  if (Object.keys(errors.value).length) {
    await nextTick()
    if (version === requestVersion) document.querySelector('[aria-invalid="true"]')?.focus()
    return
  }
  saving.value = true
  try {
    const budget = await auth.authorizedRequest('/api/budgets', { method: 'POST', body: budgetPayload(form) })
    if (version !== requestVersion) return
    await router.replace({ name: 'budget-detail', params: { id: budget.id } })
  } catch (error) {
    if (version !== requestVersion) return
    errorMessage.value = errorText(error)
    errors.value = error.fieldErrors ?? {}
  } finally { if (version === requestVersion) saving.value = false }
}

onMounted(loadPreparation)
onBeforeUnmount(resetState)
</script>

<template>
  <section aria-labelledby="create-budget-title">
    <div class="page-heading">
      <div><p class="eyebrow">Presupuestos</p><h1 id="create-budget-title">Crear presupuesto anual</h1></div>
    </div>
    <p class="page-description">Se incluirán las personas con actividad durante el ejercicio, incluidas las bajas y las incorporaciones previstas. Cada presupuesto se conserva sin modificaciones y puedes crear varios para el mismo ejercicio.</p>
    <p v-if="loading" class="notice" role="status">Consultando la cotización actual…</p>
    <div v-if="preparationError" class="notice notice-error" role="alert">
      <p>{{ preparationError }}</p>
      <p v-if="auth.state.user?.role === 'ADMIN'">La cotización se configura desde Configuración de costes en el menú.</p>
      <button type="button" class="button button-small button-secondary" :disabled="loading" @click="loadPreparation">Volver a consultar la cotización</button>
    </div>
    <form v-if="preparation && !loading" class="panel edit-panel" novalidate :aria-busy="saving" @submit.prevent="save">
      <p>Cotización empresarial actual: <strong>{{ formatPercentage(preparation.employerContributionPercentage) }}</strong>. Se aplicará la configuración vigente al confirmar.</p>
      <p v-if="errorMessage" class="notice notice-error" role="alert">{{ errorMessage }}</p>
      <fieldset :disabled="saving">
        <legend class="sr-only">Datos del presupuesto</legend>
        <FieldInput id="budget-description" v-model="form.description" label="Descripción (opcional)" :maxlength="150" hint="Por ejemplo: Inicial o Revisión de cotización." :error="errors.description" />
        <div class="form-grid">
          <FieldInput id="budget-year" v-model="form.budgetYear" label="Ejercicio" inputmode="numeric" :maxlength="9" required :error="errors.budgetYear" />
          <FieldInput id="budget-limit" v-model="form.annualCostLimit" label="Límite de coste anual" inputmode="decimal" required hint="Importe en euros, mayor que 0 y con un máximo de dos decimales." :error="errors.annualCostLimit" />
        </div>
        <div class="form-actions">
          <button type="submit" class="button button-primary" :disabled="saving">{{ saving ? 'Creando presupuesto…' : 'Confirmar presupuesto' }}</button>
        </div>
      </fieldset>
    </form>
    <div class="page-actions">
      <button type="button" class="button button-secondary" :disabled="saving" @click="returnToList">Volver</button>
    </div>
  </section>
</template>
