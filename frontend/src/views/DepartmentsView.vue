<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { auth } from '../auth/session.js'
import { errorText } from '../auth/api.js'
import { formatMoney, formatPercentage } from '../workforce/forms.js'

const router = useRouter()
const departments = ref([])
const loading = ref(true)
const errorMessage = ref('')
const estimates = ref(null)
const estimatesLoading = ref(false)
const estimatesError = ref('')
const departmentEstimates = computed(() => new Map(estimates.value?.departments.map((item) => [item.departmentId, item.totalAnnualCost]) ?? []))
let estimateVersion = 0

async function loadEstimates() {
  const version = ++estimateVersion
  estimatesLoading.value = true
  estimatesError.value = ''
  estimates.value = null
  try {
    const data = await auth.authorizedRequest('/api/budgets/current-costs')
    if (version === estimateVersion) estimates.value = data
  } catch (error) { if (version === estimateVersion) estimatesError.value = errorText(error) }
  finally { if (version === estimateVersion) estimatesLoading.value = false }
}

async function load() {
  loading.value = true
  errorMessage.value = ''
  try { departments.value = await auth.authorizedRequest('/api/workforce/departments') }
  catch (error) { errorMessage.value = errorText(error) }
  finally { loading.value = false }
}

onMounted(() => { load(); loadEstimates() })
</script>

<template>
  <section aria-labelledby="departments-title">
    <div class="page-heading">
      <div><p class="eyebrow">Personal</p><h1 id="departments-title">Departamentos</h1></div>
      <button class="button button-primary" @click="router.push('/departamentos/nuevo')">Nuevo departamento</button>
    </div>
    <p class="page-description">Mantén las áreas de la empresa y consulta cuántas personas están activas en cada una a fecha de hoy.</p>
    <p v-if="errorMessage" class="notice notice-error" role="alert">{{ errorMessage }}</p>
    <p v-if="estimatesLoading" class="notice" role="status">Actualizando costes estimados…</p>
    <p v-if="estimates" class="muted">Estimación de {{ estimates.budgetYear }} con la plantilla guardada y la cotización actual del {{ formatPercentage(estimates.employerContributionPercentage) }}. Los presupuestos existentes no se modifican.</p>
    <div v-if="estimatesError" class="notice notice-error" role="alert"><p>No se han podido consultar los costes estimados. {{ estimatesError }}</p><button class="button button-small button-secondary" :disabled="estimatesLoading" @click="loadEstimates">Volver a consultar las estimaciones</button></div>
    <div class="panel table-panel" :aria-busy="loading">
      <p v-if="loading" class="table-message" role="status">Cargando departamentos…</p>
      <div v-else-if="departments.length" class="table-scroll" tabindex="0" role="region" aria-label="Listado de departamentos">
        <table>
          <caption class="sr-only">Departamentos y personas activas a fecha de hoy</caption>
          <thead><tr><th scope="col">Código</th><th scope="col">Departamento</th><th scope="col">Personas activas hoy</th><th scope="col">Coste anual estimado</th><th scope="col">Estado</th><th scope="col"><span class="sr-only">Acciones</span></th></tr></thead>
          <tbody><tr v-for="department in departments" :key="department.id">
            <td class="department-code">{{ department.code }}</td><td class="user-name">{{ department.name }}</td>
            <td>{{ department.activeEmployeeCount }}</td><td class="numeric-cell">{{ estimates ? formatMoney(departmentEstimates.get(department.id) ?? 0) : '—' }}</td><td><span class="status-badge" :class="{ inactive: !department.active }">{{ department.active ? 'Activo' : 'Inactivo' }}</span></td>
            <td><button class="button button-small button-secondary" :aria-label="`Editar departamento ${department.name}`" @click="router.push(`/departamentos/${department.id}`)">Editar</button></td>
          </tr></tbody>
        </table>
      </div>
      <p v-else class="table-message">{{ errorMessage ? 'No se ha podido cargar el listado.' : 'Todavía no hay departamentos. Crea el primero para poder incorporar empleados.' }}</p>
    </div>
    <button v-if="errorMessage && !loading" class="button button-secondary retry-button" @click="load">Volver a cargar</button>
  </section>
</template>
