<script setup>
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { auth } from '../auth/session.js'
import { errorText } from '../auth/api.js'
import { budgetLabel } from '../budget/forms.js'
import { formatMoney } from '../workforce/forms.js'

const router = useRouter()
const budgets = ref([])
const loading = ref(true)
const listError = ref('')
let listVersion = 0

async function loadBudgets() {
  const version = ++listVersion
  loading.value = true
  listError.value = ''
  try {
    const data = await auth.authorizedRequest('/api/budgets')
    if (version === listVersion) budgets.value = data
  } catch (error) {
    if (version === listVersion) listError.value = errorText(error)
  } finally { if (version === listVersion) loading.value = false }
}

function createBudget() {
  router.push({ name: 'budget-create' })
}

function openBudget(id) {
  router.push({ name: 'budget-detail', params: { id } })
}

onMounted(loadBudgets)
onBeforeUnmount(() => { listVersion += 1 })
</script>

<template>
  <section aria-labelledby="budgets-title">
    <div class="page-heading">
      <div><p class="eyebrow">Planificación</p><h1 id="budgets-title">Presupuestos</h1></div>
      <button type="button" class="button button-primary" @click="createBudget">Crear presupuesto</button>
    </div>
    <p class="page-description">Cada presupuesto conserva una fotografía de la plantilla y de la cotización aplicada al crearlo. Puedes tener varios para el mismo ejercicio.</p>
    <p v-if="listError" class="notice notice-error" role="alert">{{ listError }}</p>
    <div class="panel table-panel" :aria-busy="loading">
      <p v-if="loading" class="table-message" role="status">Cargando presupuestos…</p>
      <p v-else-if="listError" class="table-message">No se ha podido cargar el listado.</p>
      <div v-else-if="budgets.length" class="table-scroll" tabindex="0" role="region" aria-label="Listado de presupuestos">
        <table>
          <caption class="sr-only">Presupuestos anuales conservados</caption>
          <thead><tr><th scope="col">Presupuesto</th><th scope="col">Límite anual</th><th scope="col">Coste calculado</th><th scope="col">Margen</th><th scope="col"><span class="sr-only">Acciones</span></th></tr></thead>
          <tbody><tr v-for="budget in budgets" :key="budget.id">
            <th scope="row">{{ budgetLabel(budget) }}</th><td class="numeric-cell">{{ formatMoney(budget.annualCostLimit) }}</td>
            <td class="numeric-cell">{{ formatMoney(budget.totalAnnualCost) }}</td><td class="numeric-cell" :class="{ 'negative-amount': Number(budget.margin) < 0 }">{{ formatMoney(budget.margin) }}</td>
            <td><button type="button" class="button button-small button-secondary" :aria-label="`Consultar ${budgetLabel(budget)}`" @click="openBudget(budget.id)">Consultar</button></td>
          </tr></tbody>
        </table>
      </div>
      <p v-else class="table-message">Todavía no hay presupuestos. Crea el primero para consultar sus costes y desgloses.</p>
    </div>
    <button v-if="listError && !loading" class="button button-secondary retry-button" @click="loadBudgets">Volver a cargar</button>
  </section>
</template>
