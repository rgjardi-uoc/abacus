<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { auth } from '../auth/session.js'
import { errorText } from '../auth/api.js'
import { employeeQuery, formatMoney, formatPercentage, statusLabels } from '../workforce/forms.js'

const router = useRouter()
const employees = ref([])
const departments = ref([])
const filters = reactive({ search: '', departmentId: '', status: '' })
const loading = ref(true)
const errorMessage = ref('')
let requestVersion = 0

async function load() {
  const version = ++requestVersion
  loading.value = true
  errorMessage.value = ''
  try {
    const result = await auth.authorizedRequest(`/api/workforce/employees${employeeQuery(filters)}`)
    if (version === requestVersion) employees.value = result
  } catch (error) {
    if (version === requestVersion) errorMessage.value = errorText(error)
  } finally {
    if (version === requestVersion) loading.value = false
  }
}

async function initialize() {
  try {
    departments.value = await auth.authorizedRequest('/api/workforce/departments')
    await load()
  } catch (error) {
    errorMessage.value = errorText(error)
    loading.value = false
  }
}

function clearFilters() {
  Object.assign(filters, { search: '', departmentId: '', status: '' })
  void load()
}

onMounted(initialize)
</script>

<template>
  <section aria-labelledby="employees-title">
    <div class="page-heading">
      <div><p class="eyebrow">Personal</p><h1 id="employees-title">Empleados</h1></div>
      <button type="button" class="button button-primary" @click="router.push({ name: 'employee-create' })">Nuevo empleado</button>
    </div>
    <p class="page-description">Consulta la plantilla y sus datos laborales, incluidas las incorporaciones previstas y las bajas.</p>
    <form class="panel filters-panel" role="search" aria-label="Buscar empleados" @submit.prevent="load">
      <div class="filters-grid">
        <div class="field">
          <label for="employee-search">Buscar empleados</label>
          <input id="employee-search" v-model="filters.search" type="search" placeholder="Nombre, apellidos o puesto" />
        </div>
        <div class="field">
          <label for="filter-department">Departamento</label>
          <select id="filter-department" v-model="filters.departmentId">
            <option value="">Todos los departamentos</option>
            <option v-for="department in departments" :key="department.id" :value="department.id">{{ department.name }}{{ department.active ? '' : ' (inactivo)' }}</option>
          </select>
        </div>
        <div class="field">
          <label for="filter-status">Estado</label>
          <select id="filter-status" v-model="filters.status">
            <option value="">Todos los estados</option>
            <option v-for="(label, value) in statusLabels" :key="value" :value="value">{{ label }}</option>
          </select>
        </div>
      </div>
      <div class="form-actions">
        <button type="submit" class="button button-primary" :disabled="loading">Buscar</button>
        <button type="button" class="button button-secondary" :disabled="loading" @click="clearFilters">Limpiar</button>
      </div>
    </form>
    <p v-if="errorMessage" class="notice notice-error" role="alert">{{ errorMessage }}</p>
    <div class="panel table-panel" :aria-busy="loading">
      <p v-if="loading" class="table-message" role="status">Cargando empleados…</p>
      <p v-else-if="errorMessage" class="table-message">No se ha podido cargar el listado.</p>
      <div v-else-if="employees.length" class="table-scroll" role="region" aria-label="Listado de empleados">
        <table class="employees-table">
          <caption class="sr-only">Empleados y principales datos laborales</caption>
          <thead><tr><th scope="col">Empleado</th><th scope="col">Departamento</th><th scope="col">Puesto</th><th scope="col">Salario anual (100 %)</th><th scope="col">Jornada</th><th scope="col">Estado</th><th scope="col"><span class="sr-only">Acciones</span></th></tr></thead>
          <tbody><tr v-for="employee in employees" :key="employee.id">
            <td class="user-name">{{ employee.firstName }} {{ employee.lastName }}</td>
            <td>{{ employee.departmentName }}</td><td>{{ employee.jobTitle }}</td>
            <td class="numeric-cell">{{ formatMoney(employee.annualGrossSalary) }}</td>
            <td class="numeric-cell">{{ formatPercentage(employee.workloadPercentage) }}</td>
            <td><span class="status-badge" :class="{ inactive: employee.status === 'TERMINATED', upcoming: employee.status === 'UPCOMING' }">{{ statusLabels[employee.status] }}</span></td>
            <td><button type="button" class="button button-small button-secondary" :aria-label="`Ver ficha de ${employee.firstName} ${employee.lastName}`" @click="router.push({ name: 'employee-detail', params: { id: employee.id } })">Ver ficha</button></td>
          </tr></tbody>
        </table>
      </div>
      <p v-else class="table-message" role="status">No hay empleados que coincidan con los filtros seleccionados.</p>
    </div>
    <button v-if="errorMessage && !loading" class="button button-secondary retry-button" @click="initialize">Volver a cargar</button>
  </section>
</template>
