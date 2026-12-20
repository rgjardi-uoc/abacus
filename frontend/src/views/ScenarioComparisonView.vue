<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { auth } from '../auth/session.js'
import { ApiError, errorText } from '../auth/api.js'
import { budgetLabel } from '../budget/forms.js'
import { formatMoney, formatPercentage } from '../workforce/forms.js'

const budgets = ref([])
const scenarios = ref([])
const referenceId = ref('')
const selectedIds = ref([])
const loading = ref(true)
const budgetError = ref('')
const scenarioError = ref('')
const comparing = ref(false)
const comparison = ref(null)
const comparisonError = ref('')
const budgetsById = computed(() => new Map(budgets.value.map(budget => [String(budget.id), budget])))
const selectedBudget = computed(() => budgetsById.value.get(referenceId.value))
const reference = computed(() => comparison.value?.reference ?? selectedBudget.value)
const availableScenarios = computed(() => selectedBudget.value
  ? scenarios.value.filter(scenario => budgetsById.value.get(String(scenario.budgetId))?.budgetYear === selectedBudget.value.budgetYear)
  : [])
let loadVersion = 0
let comparisonVersion = 0

function clearComparison() {
  comparisonVersion += 1
  comparison.value = null
  comparisonError.value = ''
  comparing.value = false
}

function resetState() {
  loadVersion += 1
  clearComparison()
  budgets.value = []
  scenarios.value = []
  referenceId.value = ''
  selectedIds.value = []
  loading.value = false
  budgetError.value = ''
  scenarioError.value = ''
}

async function load() {
  resetState()
  const version = loadVersion
  loading.value = true
  const [budgetResult, scenarioResult] = await Promise.allSettled([
    auth.authorizedRequest('/api/budgets'), auth.authorizedRequest('/api/scenarios'),
  ])
  if (version !== loadVersion) return
  if (budgetResult.status === 'fulfilled') budgets.value = budgetResult.value
  else budgetError.value = errorText(budgetResult.reason)
  if (scenarioResult.status === 'fulfilled') scenarios.value = scenarioResult.value
  else scenarioError.value = errorText(scenarioResult.reason)
  loading.value = false
}

async function compare() {
  if (!selectedBudget.value || !selectedIds.value.length || comparing.value || loading.value || scenarioError.value) return
  const version = ++comparisonVersion
  comparison.value = null
  comparisonError.value = ''
  comparing.value = true
  try {
    const data = await auth.authorizedRequest('/api/scenarios/compare', {
      method: 'POST', body: { budgetId: referenceId.value, scenarioIds: [...selectedIds.value] },
    })
    if (version === comparisonVersion) comparison.value = data
  } catch (error) {
    if (version === comparisonVersion) comparisonError.value = error.fieldErrors?.scenarioIds ?? errorText(error)
  } finally { if (version === comparisonVersion) comparing.value = false }
}

function scenarioBudgetLabel(item) {
  const budget = item.budget ?? budgetsById.value.get(String(item.budgetId))
  return budget ? budgetLabel(budget) : 'Presupuesto no disponible'
}

function formatDifference(value) {
  return `${Number(value) > 0 ? '+' : ''}${formatMoney(value)}`
}

function alternativeError(error) {
  return errorText(new ApiError(error.code))
}

watch(referenceId, () => {
  selectedIds.value = []
  clearComparison()
})
watch(selectedIds, clearComparison)
onMounted(load)
onBeforeUnmount(resetState)
</script>

<template>
  <section aria-labelledby="comparison-title">
    <div class="page-heading"><div><p class="eyebrow">Planificación</p><h1 id="comparison-title">Comparador</h1></div></div>
    <p class="page-description">Elige un presupuesto de referencia y compara escenarios del mismo ejercicio, aunque partan de presupuestos diferentes.</p>
    <p v-if="loading" class="notice" role="status">Cargando presupuestos y escenarios…</p>
    <p v-if="budgetError" class="notice notice-error" role="alert">{{ budgetError }}</p>
    <p v-if="scenarioError" class="notice notice-error" role="alert">{{ scenarioError }} No se pueden seleccionar escenarios.</p>
    <button v-if="(budgetError || scenarioError) && !loading" type="button" class="button button-secondary comparison-retry" @click="load">Volver a cargar</button>
    <p v-if="!loading && !budgetError && !budgets.length" class="notice">Necesitas un presupuesto para comparar alternativas. Puedes crearlo desde Presupuestos en el menú.</p>

    <form v-if="!loading && budgets.length" class="panel edit-panel" :aria-busy="comparing" @submit.prevent="compare">
      <div class="field">
        <label for="comparison-budget">Presupuesto de referencia</label>
        <select id="comparison-budget" v-model="referenceId">
          <option value="">Selecciona un presupuesto</option>
          <option v-for="budget in budgets" :key="budget.id" :value="String(budget.id)">{{ budgetLabel(budget) }}</option>
        </select>
      </div>
      <fieldset v-if="selectedBudget && !scenarioError">
        <legend class="comparison-legend">Escenarios del ejercicio {{ selectedBudget.budgetYear }}</legend>
        <ul v-if="availableScenarios.length" class="comparison-options">
          <li v-for="scenario in availableScenarios" :key="scenario.id">
            <label class="comparison-option" :for="`comparison-scenario-${scenario.id}`">
              <input :id="`comparison-scenario-${scenario.id}`" v-model="selectedIds" type="checkbox" :value="String(scenario.id)" />
              <span><strong>{{ scenario.name }}</strong><span class="muted comparison-budget-label">{{ scenarioBudgetLabel(scenario) }}</span></span>
            </label>
          </li>
        </ul>
        <p v-else class="notice">No hay escenarios para este ejercicio. Puedes crearlos desde Escenarios en el menú.</p>
      </fieldset>
      <p v-if="selectedBudget && !selectedIds.length && availableScenarios.length && !scenarioError" class="field-help">Selecciona uno o varios escenarios para completar la comparación. Mientras tanto se muestra únicamente la referencia.</p>
      <p v-if="comparisonError" class="notice notice-error" role="alert">{{ comparisonError }}</p>
      <div v-if="availableScenarios.length && !scenarioError" class="form-actions">
        <button type="submit" class="button button-primary" :disabled="comparing || !selectedIds.length">{{ comparing ? 'Comparando…' : 'Comparar escenarios' }}</button>
      </div>
    </form>

    <section v-if="reference" class="panel comparison-reference" aria-labelledby="reference-title">
      <h2 id="reference-title">Presupuesto de referencia</h2>
      <p class="comparison-budget-name">{{ budgetLabel(reference) }}</p>
      <dl class="comparison-metrics">
        <div><dt>Coste anual</dt><dd>{{ formatMoney(reference.totalAnnualCost) }}</dd></div>
        <div><dt>Límite anual</dt><dd>{{ formatMoney(reference.annualCostLimit) }}</dd></div>
        <div><dt>Margen disponible</dt><dd :class="{ 'negative-amount': Number(reference.margin) < 0 }">{{ formatMoney(reference.margin) }}</dd></div>
        <div><dt>Cotización</dt><dd>{{ formatPercentage(reference.appliedEmployerContributionPercentage) }}</dd></div>
      </dl>
    </section>

    <p v-if="comparing" class="notice" role="status">Calculando las alternativas seleccionadas…</p>
    <section v-if="comparison?.alternatives.length" class="comparison-results" aria-labelledby="results-title">
      <h2 id="results-title">Comparación de alternativas</h2>
      <p class="muted">La diferencia se calcula frente al presupuesto de referencia. El margen utiliza el límite propio de cada escenario.</p>
      <div class="comparison-cards">
        <article v-for="alternative in comparison.alternatives" :key="alternative.id" class="panel comparison-card">
          <h3>{{ alternative.name ?? 'Escenario no disponible' }}</h3>
          <p class="muted comparison-budget-name">Presupuesto de origen: {{ scenarioBudgetLabel(alternative) }}</p>
          <p v-if="alternative.error" class="notice notice-error" role="alert">{{ alternativeError(alternative.error) }}</p>
          <dl v-else class="comparison-metrics">
            <div><dt>Coste anual simulado</dt><dd>{{ formatMoney(alternative.totalAnnualCost) }}</dd></div>
            <div><dt>Diferencia frente a la referencia</dt><dd>{{ formatDifference(alternative.difference) }}</dd></div>
            <div><dt>Límite propio</dt><dd>{{ formatMoney(alternative.budget.annualCostLimit) }}</dd></div>
            <div><dt>Margen disponible</dt><dd :class="{ 'negative-amount': Number(alternative.margin) < 0 }">{{ formatMoney(alternative.margin) }}</dd></div>
            <div><dt>Cotización propia</dt><dd>{{ formatPercentage(alternative.budget.appliedEmployerContributionPercentage) }}</dd></div>
          </dl>
        </article>
      </div>
    </section>
  </section>
</template>

<style scoped>
.comparison-retry { margin-bottom: 1.5rem; }
.comparison-legend { margin-bottom: 0.75rem; font-weight: 600; }
.comparison-options { display: grid; grid-template-columns: repeat(auto-fit, minmax(min(100%, 20rem), 1fr)); gap: 0.75rem; margin: 0 0 1.25rem; padding: 0; list-style: none; }
.comparison-option { display: flex; align-items: flex-start; gap: 0.75rem; height: 100%; padding: 0.85rem; border: 1px solid #d7e3eb; border-radius: 0.35rem; cursor: pointer; }
.comparison-option input { flex-shrink: 0; margin-top: 0.25rem; }
.comparison-option > span { min-width: 0; overflow-wrap: anywhere; }
.comparison-budget-label { display: block; font-size: 0.875rem; }
.comparison-reference { padding: 1.5rem; margin-bottom: 2rem; background: #edf4f7; border-color: #b6cfdc; }
.comparison-reference h2 { margin-bottom: 0.5rem; }
.comparison-budget-name { margin: 0 0 1.25rem; overflow-wrap: anywhere; }
.comparison-reference > .comparison-budget-name { font-weight: 600; }
.comparison-metrics { display: grid; grid-template-columns: repeat(auto-fit, minmax(min(100%, 15rem), 1fr)); gap: 1rem 1.5rem; margin: 0; font-variant-numeric: tabular-nums; }
.comparison-metrics > div { min-width: 0; }
.comparison-metrics dt { font-size: 0.875rem; color: #526979; }
.comparison-metrics dd { margin: 0.25rem 0 0; font-size: 1.125rem; font-weight: 650; overflow-wrap: anywhere; }
.comparison-cards { display: grid; grid-template-columns: repeat(auto-fit, minmax(min(100%, 27rem), 1fr)); gap: 1.25rem; }
.comparison-card { min-width: 0; padding: 1.5rem; }
.comparison-card h3 { margin: 0 0 0.5rem; font-size: 1.125rem; overflow-wrap: anywhere; }
.comparison-card .notice { margin-bottom: 0; }
@media (max-width: 46rem) {
  .comparison-reference, .comparison-card { padding: 1.25rem; }
}
</style>
