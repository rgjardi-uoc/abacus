<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { auth } from '../auth/session.js'
import { errorText } from '../auth/api.js'
import { budgetLabel } from '../budget/forms.js'
import { formatMoney } from '../workforce/forms.js'

const activeEmployees = ref(null)
const staffError = ref('')
const budgets = ref([])
const selectedId = ref('')
const budget = ref(null)
const loading = ref(true)
const budgetLoading = ref(false)
const listError = ref('')
const budgetError = ref('')
const largestDepartmentCost = computed(() => Math.max(0, ...(budget.value?.departments.map((department) => Number(department.totalAnnualCost)) ?? [])))
let requestVersion = 0

async function loadStaff() {
  staffError.value = ''
  activeEmployees.value = null
  try { activeEmployees.value = (await auth.authorizedRequest('/api/workforce/employees?status=ACTIVE')).length }
  catch (error) { staffError.value = errorText(error) }
}

async function loadBudgets() {
  loading.value = true
  listError.value = ''
  try {
    budgets.value = await auth.authorizedRequest('/api/budgets')
    const currentYear = Number(new Intl.DateTimeFormat('en', { year: 'numeric', timeZone: 'Europe/Madrid' }).format(new Date()))
    selectedId.value = budgets.value.find((item) => item.budgetYear === currentYear)?.id ?? budgets.value[0]?.id ?? ''
  } catch (error) { listError.value = errorText(error) }
  finally { loading.value = false }
}

async function loadBudget() {
  const version = ++requestVersion
  budget.value = null
  budgetError.value = ''
  budgetLoading.value = false
  if (!selectedId.value) return
  budgetLoading.value = true
  try {
    const data = await auth.authorizedRequest(`/api/budgets/${selectedId.value}`)
    if (version === requestVersion) budget.value = data
  } catch (error) {
    if (version === requestVersion) budgetError.value = errorText(error)
  } finally { if (version === requestVersion) budgetLoading.value = false }
}

function barWidth(cost) {
  return largestDepartmentCost.value > 0 ? `${Number(cost) / largestDepartmentCost.value * 100}%` : '0%'
}

watch(selectedId, loadBudget)
onMounted(() => { void loadStaff(); void loadBudgets() })
</script>

<template>
  <section v-if="auth.state.user" aria-labelledby="home-title">
    <div class="page-heading">
      <div><p class="eyebrow">Tu espacio de trabajo</p><h1 id="home-title">Inicio</h1></div>
    </div>
    <p class="page-description">Hola, {{ auth.state.user.fullName }}. Consulta la plantilla activa hoy y el presupuesto que quieras revisar.</p>
    <p v-if="auth.state.notice" class="notice" role="status">{{ auth.state.notice }}</p>
    <div v-if="staffError" class="notice notice-error" role="alert"><p>No se ha podido consultar la plantilla activa: {{ staffError }}</p><button class="button button-small button-secondary" @click="loadStaff">Volver a consultar la plantilla</button></div>
    <div v-if="listError" class="notice notice-error" role="alert"><p>{{ listError }}</p><button class="button button-small button-secondary" @click="loadBudgets">Volver a consultar presupuestos</button></div>
    <div v-if="loading" class="notice" role="status">Cargando presupuestos…</div>
    <div v-else-if="budgets.length" class="field year-selector">
      <label for="dashboard-budget">Presupuesto</label>
      <select id="dashboard-budget" v-model="selectedId"><option v-for="item in budgets" :key="item.id" :value="item.id">{{ budgetLabel(item) }}</option></select>
    </div>
    <p v-if="budgetLoading" class="notice" role="status">Consultando presupuesto…</p>
    <div v-if="budgetError" class="notice notice-error" role="alert"><p>{{ budgetError }}</p><button class="button button-small button-secondary" @click="loadBudget">Volver a consultar el presupuesto</button></div>
    <dl class="metric-grid dashboard-metrics">
      <div class="panel metric"><dt>Empleados activos hoy</dt><dd>{{ activeEmployees ?? '—' }}</dd></div>
      <div class="panel metric"><dt>Coste anual presupuestado</dt><dd>{{ budget ? formatMoney(budget.totalAnnualCost) : '—' }}</dd></div>
      <div class="panel metric"><dt>Límite anual</dt><dd>{{ budget ? formatMoney(budget.annualCostLimit) : '—' }}</dd></div>
      <div class="panel metric"><dt>Margen disponible</dt><dd :class="{ 'negative-amount': budget && Number(budget.margin) < 0 }">{{ budget ? formatMoney(budget.margin) : '—' }}</dd></div>
    </dl>
    <section v-if="budget" class="panel distribution-panel" aria-labelledby="distribution-title">
      <div class="page-heading"><h2 id="distribution-title">Coste anual por departamento - {{ budgetLabel(budget) }}</h2></div>
      <p class="muted">Importes conservados en el presupuesto. La plantilla activa hoy se consulta de forma independiente.</p>
      <dl class="cost-bars">
        <div v-for="department in budget.departments" :key="department.departmentId" class="cost-bar">
          <dt>{{ department.departmentName }}</dt><dd><span class="cost-bar-track" aria-hidden="true"><span :style="{ width: barWidth(department.totalAnnualCost) }"></span></span><strong>{{ formatMoney(department.totalAnnualCost) }}</strong></dd>
        </div>
      </dl>
    </section>
    <div v-else-if="!loading && !listError && !budgets.length" class="panel empty-panel">
      <h2>Todavía no hay presupuestos</h2><p>Puedes crear un presupuesto anual desde Presupuestos en el menú para consultar sus costes, límite y distribución por departamentos.</p>
    </div>
  </section>
</template>
