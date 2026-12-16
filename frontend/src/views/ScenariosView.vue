<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { auth } from '../auth/session.js'
import { errorText } from '../auth/api.js'
import { budgetLabel } from '../budget/forms.js'

const router = useRouter()
const scenarios = ref([])
const budgets = ref([])
const loading = ref(true)
const errorMessage = ref('')
const budgetError = ref('')
const budgetLabels = computed(() => new Map(budgets.value.map((budget) => [String(budget.id), budgetLabel(budget)])))
let requestVersion = 0

async function load() {
  const version = ++requestVersion
  scenarios.value = []
  budgets.value = []
  loading.value = true
  errorMessage.value = ''
  budgetError.value = ''
  const [scenarioResult, budgetResult] = await Promise.allSettled([
    auth.authorizedRequest('/api/scenarios'), auth.authorizedRequest('/api/budgets'),
  ])
  if (version !== requestVersion) return
  if (scenarioResult.status === 'fulfilled') scenarios.value = scenarioResult.value
  else errorMessage.value = errorText(scenarioResult.reason)
  if (budgetResult.status === 'fulfilled') budgets.value = budgetResult.value
  else budgetError.value = errorText(budgetResult.reason)
  loading.value = false
}

onMounted(load)
onBeforeUnmount(() => { requestVersion += 1 })
</script>

<template>
  <section aria-labelledby="scenarios-title">
    <div class="page-heading">
      <div><p class="eyebrow">Planificación</p><h1 id="scenarios-title">Escenarios</h1></div>
      <button type="button" class="button button-primary" @click="router.push({ name: 'scenario-create' })">Nuevo escenario</button>
    </div>
    <p class="page-description">Simula cambios sobre un presupuesto conservado. Los ajustes no modifican la plantilla ni el presupuesto original.</p>
    <p v-if="errorMessage" class="notice notice-error" role="alert">{{ errorMessage }}</p>
    <p v-if="budgetError" class="notice notice-error" role="alert">{{ budgetError }} No se pueden consultar los presupuestos base del listado.</p>
    <div class="panel table-panel" :aria-busy="loading">
      <p v-if="loading" class="table-message" role="status">Cargando escenarios…</p>
      <p v-else-if="errorMessage" class="table-message">No se ha podido cargar el listado.</p>
      <div v-else-if="scenarios.length" class="table-scroll" tabindex="0" role="region" aria-label="Listado de escenarios">
        <table>
          <caption class="sr-only">Escenarios de simulación</caption>
          <thead><tr><th scope="col">Nombre</th><th scope="col">Presupuesto base</th><th scope="col">Ajustes</th><th scope="col"><span class="sr-only">Acciones</span></th></tr></thead>
          <tbody><tr v-for="scenario in scenarios" :key="scenario.id">
            <th scope="row">{{ scenario.name }}</th>
            <td>{{ budgetLabels.get(String(scenario.budgetId)) ?? 'Presupuesto no disponible' }}</td>
            <td>{{ scenario.adjustmentCount }}</td>
            <td><button type="button" class="button button-small button-secondary" :aria-label="`Consultar escenario ${scenario.name}`" @click="router.push({ name: 'scenario-detail', params: { id: scenario.id } })">Consultar</button></td>
          </tr></tbody>
        </table>
      </div>
      <p v-else class="table-message">Todavía no hay escenarios. Crea uno para simular los cambios de personal.</p>
    </div>
    <button v-if="(errorMessage || budgetError) && !loading" type="button" class="button button-secondary retry-button" @click="load">Volver a cargar</button>
  </section>
</template>
