<script setup>
import { onBeforeUnmount, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import CostBreakdown from '../components/CostBreakdown.vue'
import { auth } from '../auth/session.js'
import { errorText } from '../auth/api.js'
import { formatCreatedAt } from '../budget/forms.js'
import { formatMoney, formatPercentage } from '../workforce/forms.js'

const route = useRoute()
const router = useRouter()
const budget = ref(null)
const loading = ref(true)
const errorMessage = ref('')
let requestVersion = 0

async function load() {
  const version = ++requestVersion
  budget.value = null
  loading.value = true
  errorMessage.value = ''
  try {
    const data = await auth.authorizedRequest(`/api/budgets/${route.params.id}`)
    if (version === requestVersion) budget.value = data
  } catch (error) {
    if (version === requestVersion) errorMessage.value = errorText(error)
  } finally { if (version === requestVersion) loading.value = false }
}

function goBack() {
  requestVersion += 1
  budget.value = null
  errorMessage.value = ''
  loading.value = false
  router.push('/presupuestos')
}

watch(() => route.params.id, load, { immediate: true })
onBeforeUnmount(() => { requestVersion += 1 })
</script>

<template>
  <section aria-labelledby="budget-title">
    <p class="eyebrow">Presupuestos</p><h1 id="budget-title">{{ budget ? `Presupuesto ${budget.budgetYear}` : 'Detalle de presupuesto' }}</h1>
    <p v-if="loading" class="notice loading-notice" role="status">Cargando presupuesto…</p>
    <p v-if="errorMessage" class="notice notice-error loading-notice" role="alert">{{ errorMessage }}</p>
    <button v-if="errorMessage && !loading" class="button button-secondary" @click="load">Volver a cargar</button>
    <template v-if="budget">
      <p class="page-description">Fotografía creada el {{ formatCreatedAt(budget.createdAt) }} con {{ budget.employeeCount }} empleados y una cotización del {{ formatPercentage(budget.appliedEmployerContributionPercentage) }}. Los cambios posteriores en personal o cotización no modifican este presupuesto.</p>
      <dl class="metric-grid">
        <div class="panel metric"><dt>Coste anual</dt><dd>{{ formatMoney(budget.totalAnnualCost) }}</dd></div>
        <div class="panel metric"><dt>Límite anual</dt><dd>{{ formatMoney(budget.annualCostLimit) }}</dd></div>
        <div class="panel metric"><dt>Margen disponible</dt><dd :class="{ 'negative-amount': Number(budget.margin) < 0 }">{{ formatMoney(budget.margin) }}</dd></div>
      </dl>
      <p v-if="Number(budget.margin) < 0" class="notice">El coste previsto supera el límite anual. El margen negativo se conserva en este presupuesto.</p>
      <CostBreakdown :budget-year="budget.budgetYear" :departments="budget.departments" :monthly-costs="budget.monthlyCosts" :total-annual-cost="budget.totalAnnualCost" />
    </template>
    <div class="page-actions">
      <button type="button" class="button button-secondary" @click="goBack">Volver</button>
    </div>
  </section>
</template>
