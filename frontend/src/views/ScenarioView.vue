<script setup>
import { computed, nextTick, onBeforeUnmount, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import FieldInput from '../components/FieldInput.vue'
import CostBreakdown from '../components/CostBreakdown.vue'
import { auth } from '../auth/session.js'
import { errorText } from '../auth/api.js'
import { budgetLabel } from '../budget/forms.js'
import { formatMoney, formatPercentage } from '../workforce/forms.js'
import { adjustmentErrors, adjustmentLabels, adjustmentPayload, emptyAdjustment, formatEffectiveDate, scenarioErrors, scenarioPayload } from '../scenario/forms.js'

const route = useRoute()
const router = useRouter()
const scenario = ref(null)
const loading = ref(false)
const loadError = ref('')
const saving = ref(false)
const adding = ref(false)
const removingId = ref(null)
const calculating = ref(false)
const metadataError = ref('')
const adjustmentError = ref('')
const calculationError = ref('')
const successMessage = ref('')
const errors = ref({})
const metadataErrors = ref({})
const calculation = ref(null)
const departments = ref([])
const departmentsLoading = ref(false)
const departmentsError = ref('')
const form = reactive({ name: '', description: '' })
const adjustment = reactive(emptyAdjustment(''))
const writing = computed(() => saving.value || adding.value || removingId.value !== null)
const busy = computed(() => writing.value || calculating.value)
const hasSalaryIncrease = computed(() => scenario.value?.adjustments.some((item) => item.adjustmentType === 'SALARY_INCREASE') ?? false)
const employees = computed(() => scenario.value?.baseBudget.lines ?? [])
const employeeNames = computed(() => new Map(employees.value.map((employee) => [String(employee.sourceEmployeeId), employee.employeeFullName])))
const dateYear = computed(() => String(scenario.value?.baseBudget.budgetYear ?? '').padStart(4, '0'))
const dateInputType = computed(() => scenario.value?.baseBudget.budgetYear > 9999 ? 'text' : 'date')
const dateHint = computed(() => dateInputType.value === 'text' ? `Formato año-mes-día, por ejemplo ${dateYear.value}-01-01.` : '')
const dateLabel = computed(() => ({ HIRE: 'Fecha de incorporación', TERMINATION: 'Fecha de baja' })[adjustment.adjustmentType] ?? 'Fecha de efecto')
let requestVersion = 0

function resetState() {
  requestVersion += 1
  scenario.value = null
  loading.value = false
  loadError.value = ''
  saving.value = false
  adding.value = false
  removingId.value = null
  calculating.value = false
  metadataError.value = ''
  adjustmentError.value = ''
  calculationError.value = ''
  successMessage.value = ''
  errors.value = {}
  metadataErrors.value = {}
  calculation.value = null
  departments.value = []
  departmentsLoading.value = false
  departmentsError.value = ''
  Object.assign(form, { name: '', description: '' })
  Object.assign(adjustment, emptyAdjustment(''))
}

function returnToList() {
  if (writing.value) return
  resetState()
  router.push('/escenarios')
}

async function load() {
  resetState()
  const version = requestVersion
  loading.value = true
  try {
    const data = await auth.authorizedRequest(`/api/scenarios/${route.params.id}`)
    if (version !== requestVersion) return
    scenario.value = data
    Object.assign(form, { name: data.name, description: data.description ?? '' })
    Object.assign(adjustment, emptyAdjustment(data.baseBudget.budgetYear, hasSalaryIncrease.value))
    if (route.query.created === '1') successMessage.value = 'El escenario se ha creado correctamente.'
  } catch (error) {
    if (version === requestVersion) loadError.value = errorText(error)
  } finally { if (version === requestVersion) loading.value = false }
}

async function loadDepartments() {
  if (departmentsLoading.value) return
  const version = requestVersion
  departmentsLoading.value = true
  departmentsError.value = ''
  try {
    const data = await auth.authorizedRequest('/api/workforce/departments')
    if (version === requestVersion) departments.value = data
  } catch (error) {
    if (version === requestVersion) departmentsError.value = errorText(error)
  } finally { if (version === requestVersion) departmentsLoading.value = false }
}

async function focusFirstError(version) {
  await nextTick()
  if (version === requestVersion) document.querySelector('[aria-invalid="true"]')?.focus()
}

async function save() {
  if (busy.value || !scenario.value) return
  const version = requestVersion
  metadataErrors.value = scenarioErrors(form)
  metadataError.value = ''
  successMessage.value = ''
  if (Object.keys(metadataErrors.value).length) return focusFirstError(version)
  saving.value = true
  try {
    const data = await auth.authorizedRequest(`/api/scenarios/${scenario.value.id}`, { method: 'PUT', body: scenarioPayload(form) })
    if (version !== requestVersion) return
    scenario.value = data
    Object.assign(form, { name: data.name, description: data.description ?? '' })
    successMessage.value = 'Los datos del escenario se han guardado.'
  } catch (error) {
    if (version !== requestVersion) return
    metadataError.value = errorText(error)
    metadataErrors.value = error.fieldErrors ?? {}
    if (Object.hasOwn(metadataErrors.value, 'name')) metadataErrors.value.name = 'Introduce un nombre de hasta 150 caracteres.'
  } finally { if (version === requestVersion) saving.value = false }
}

async function addAdjustment() {
  if (busy.value || !scenario.value || (adjustment.adjustmentType === 'HIRE' && departmentsLoading.value)) return
  const version = requestVersion
  errors.value = adjustmentErrors(adjustment, scenario.value.baseBudget.budgetYear)
  adjustmentError.value = ''
  successMessage.value = ''
  if (Object.keys(errors.value).length) return focusFirstError(version)
  adding.value = true
  try {
    const data = await auth.authorizedRequest(`/api/scenarios/${scenario.value.id}/adjustments`, { method: 'POST', body: adjustmentPayload(adjustment) })
    if (version !== requestVersion) return
    scenario.value = data
    calculation.value = null
    calculationError.value = ''
    Object.assign(adjustment, emptyAdjustment(data.baseBudget.budgetYear, hasSalaryIncrease.value))
    successMessage.value = 'El ajuste se ha añadido al escenario.'
  } catch (error) {
    if (version !== requestVersion) return
    adjustmentError.value = errorText(error)
    errors.value = error.fieldErrors ?? {}
    if (error.code === 'DEPARTMENT_NOT_FOUND') errors.value.hireDepartmentId = errorText(error)
    if (error.code === 'EMPLOYEE_NOT_ACTIVE' || error.code === 'EMPLOYEE_NOT_IN_BUDGET') errors.value.sourceEmployeeId = errorText(error)
  } finally { if (version === requestVersion) adding.value = false }
}

async function removeAdjustment(id) {
  if (busy.value || !scenario.value) return
  const version = requestVersion
  removingId.value = id
  adjustmentError.value = ''
  successMessage.value = ''
  try {
    await auth.authorizedRequest(`/api/scenarios/${scenario.value.id}/adjustments/${id}`, { method: 'DELETE' })
    if (version !== requestVersion) return
    scenario.value = { ...scenario.value, adjustments: scenario.value.adjustments.filter((item) => item.id !== id) }
    calculation.value = null
    calculationError.value = ''
    successMessage.value = 'El ajuste se ha eliminado del escenario.'
  } catch (error) {
    if (version === requestVersion) adjustmentError.value = errorText(error)
  } finally { if (version === requestVersion) removingId.value = null }
}

async function calculate() {
  if (busy.value || !scenario.value) return
  const version = requestVersion
  calculating.value = true
  calculation.value = null
  calculationError.value = ''
  try {
    const data = await auth.authorizedRequest(`/api/scenarios/${scenario.value.id}/calculate`, { method: 'POST' })
    if (version === requestVersion) calculation.value = data
  } catch (error) {
    if (version === requestVersion) calculationError.value = errorText(error)
  } finally { if (version === requestVersion) calculating.value = false }
}

watch(() => adjustment.adjustmentType, async (type) => {
  errors.value = {}
  adjustmentError.value = ''
  if (type === 'HIRE' && !departments.value.length && !departmentsLoading.value) await loadDepartments()
})
watch(() => route.params.id, load, { immediate: true })
onBeforeUnmount(resetState)
</script>

<template>
  <section aria-labelledby="scenario-title">
    <div class="page-heading"><div><p class="eyebrow">Escenarios</p><h1 id="scenario-title">Detalle del escenario</h1></div></div>
    <p v-if="loading" class="notice" role="status">Cargando escenario…</p>
    <p v-if="loadError" class="notice notice-error" role="alert">{{ loadError }}</p>
    <button v-if="loadError && !loading" type="button" class="button button-secondary" @click="load">Volver a cargar</button>
    <p v-if="successMessage" class="notice notice-success" role="status">{{ successMessage }}</p>
    <template v-if="scenario">
      <p class="page-description">Presupuesto base: <strong>{{ budgetLabel(scenario.baseBudget) }}</strong>, con coste anual de <strong>{{ formatMoney(scenario.baseBudget.totalAnnualCost) }}</strong> y cotización del <strong>{{ formatPercentage(scenario.baseBudget.appliedEmployerContributionPercentage) }}</strong>. La simulación conserva las condiciones de ese presupuesto.</p>
      <form class="panel edit-panel" novalidate :aria-busy="saving" @submit.prevent="save">
        <h2>Datos del escenario</h2>
        <p v-if="metadataError" class="notice notice-error" role="alert">{{ metadataError }}</p>
        <fieldset :disabled="busy">
          <legend class="sr-only">Nombre y descripción</legend>
          <FieldInput id="scenario-name" v-model="form.name" label="Nombre" :maxlength="150" required :error="metadataErrors.name" />
          <div class="field"><label for="scenario-description">Descripción (opcional)</label><textarea id="scenario-description" v-model="form.description" rows="3"></textarea></div>
          <button type="submit" class="button button-primary" :disabled="busy">{{ saving ? 'Guardando…' : 'Guardar datos' }}</button>
        </fieldset>
      </form>

      <h2>Ajustes del escenario</h2>
      <p v-if="adjustmentError" class="notice notice-error" role="alert">{{ adjustmentError }}</p>
      <div class="panel table-panel scenario-adjustments">
        <div v-if="scenario.adjustments.length" class="table-scroll" role="region" aria-label="Ajustes del escenario">
          <table>
            <caption class="sr-only">Cambios guardados en la simulación</caption>
            <thead><tr><th scope="col">Tipo</th><th scope="col">Fecha de efecto</th><th scope="col">Detalle</th><th scope="col"><span class="sr-only">Acciones</span></th></tr></thead>
            <tbody><tr v-for="item in scenario.adjustments" :key="item.id">
              <th scope="row">{{ adjustmentLabels[item.adjustmentType] }}</th><td>{{ formatEffectiveDate(item.effectiveDate) }}</td>
              <td>
                <template v-if="item.adjustmentType === 'SALARY_INCREASE'">{{ formatPercentage(item.salaryIncreasePercentage) }} sobre el salario base de la plantilla del presupuesto.</template>
                <template v-else-if="item.adjustmentType === 'HIRE'">
                  <strong>{{ item.hireFullName }}</strong><br />{{ item.hireJobTitle }} · {{ item.hireDepartmentName }}<br />
                  Salario: {{ formatMoney(item.hireAnnualGrossSalary) }} · Complementos: {{ formatMoney(item.hireAnnualSalarySupplements) }}<br />Jornada: {{ formatPercentage(item.hireWorkloadPercentage) }}
                </template>
                <template v-else>{{ employeeNames.get(String(item.sourceEmployeeId)) ?? 'Empleado del presupuesto' }}<span v-if="item.adjustmentType === 'WORKLOAD_CHANGE'"> · {{ formatPercentage(item.newWorkloadPercentage) }}</span></template>
              </td>
              <td><button type="button" class="button button-small button-secondary" :disabled="busy" :aria-label="`Eliminar ${adjustmentLabels[item.adjustmentType]} del ${formatEffectiveDate(item.effectiveDate)}`" @click="removeAdjustment(item.id)">{{ removingId === item.id ? 'Eliminando…' : 'Eliminar' }}</button></td>
            </tr></tbody>
          </table>
        </div>
        <p v-else class="table-message">El escenario todavía no tiene ajustes. Su cálculo coincide con el presupuesto base.</p>
      </div>

      <form class="panel edit-panel" novalidate :aria-busy="adding" @submit.prevent="addAdjustment">
        <h2>Nuevo ajuste</h2>
        <fieldset :disabled="busy">
          <legend class="sr-only">Datos del ajuste</legend>
          <div class="form-grid">
            <div class="field">
              <label for="adjustment-type">Tipo de ajuste</label>
              <select id="adjustment-type" v-model="adjustment.adjustmentType" :aria-invalid="!!errors.adjustmentType" :aria-describedby="errors.adjustmentType ? 'adjustment-type-error' : undefined">
                <option v-for="(label, type) in adjustmentLabels" :key="type" :value="type" :disabled="type === 'SALARY_INCREASE' && hasSalaryIncrease">{{ label }}</option>
              </select>
              <p v-if="errors.adjustmentType" id="adjustment-type-error" class="field-error">{{ errors.adjustmentType }}</p>
            </div>
            <FieldInput id="adjustment-date" v-model="adjustment.effectiveDate" :label="dateLabel" :type="dateInputType" :min="`${dateYear}-01-01`" :max="`${dateYear}-12-31`" required :hint="dateHint" :error="errors.effectiveDate" />

            <template v-if="adjustment.adjustmentType === 'SALARY_INCREASE'">
              <FieldInput id="adjustment-salary" v-model="adjustment.salaryIncreasePercentage" label="Subida salarial (%)" inputmode="decimal" required :error="errors.salaryIncreasePercentage" />
              <p class="field-help">Una única subida por escenario y ejercicio. Afecta al salario base de la plantilla del presupuesto, conserva los complementos y no se aplica a las contrataciones simuladas.</p>
            </template>

            <template v-if="adjustment.adjustmentType === 'TERMINATION' || adjustment.adjustmentType === 'WORKLOAD_CHANGE'">
              <div class="field">
                <label for="adjustment-employee">Empleado del presupuesto</label>
                <select id="adjustment-employee" v-model="adjustment.sourceEmployeeId" required :aria-invalid="!!errors.sourceEmployeeId" :aria-describedby="errors.sourceEmployeeId ? 'adjustment-employee-error' : undefined">
                  <option value="">Selecciona un empleado</option><option v-for="employee in employees" :key="employee.sourceEmployeeId" :value="String(employee.sourceEmployeeId)">{{ employee.employeeFullName }} · {{ employee.departmentName }}</option>
                </select>
                <p v-if="errors.sourceEmployeeId" id="adjustment-employee-error" class="field-error">{{ errors.sourceEmployeeId }}</p>
              </div>
              <FieldInput v-if="adjustment.adjustmentType === 'WORKLOAD_CHANGE'" id="adjustment-workload" v-model="adjustment.newWorkloadPercentage" label="Nueva jornada (%)" inputmode="decimal" required hint="Entre el 0 % y el 100 %. Se aplica desde la fecha de efecto." :error="errors.newWorkloadPercentage" />
              <p v-else class="field-help">El empleado genera coste hasta el día de baja incluido.</p>
            </template>

            <template v-if="adjustment.adjustmentType === 'HIRE'">
              <FieldInput id="hire-name" v-model="adjustment.hireFullName" label="Nombre y apellidos" :maxlength="221" required :error="errors.hireFullName" />
              <FieldInput id="hire-job" v-model="adjustment.hireJobTitle" label="Puesto" :maxlength="100" required :error="errors.hireJobTitle" />
              <div class="field">
                <label for="hire-department">Departamento</label>
                <select id="hire-department" v-model="adjustment.hireDepartmentId" required :disabled="departmentsLoading" :aria-invalid="!!errors.hireDepartmentId" :aria-describedby="errors.hireDepartmentId ? 'hire-department-error' : 'hire-department-help'">
                  <option value="">{{ departmentsLoading ? 'Cargando departamentos…' : 'Selecciona un departamento' }}</option>
                  <option v-for="department in departments" :key="department.id" :value="String(department.id)">{{ department.name }}{{ department.active ? '' : ' (inactivo)' }}</option>
                </select>
                <p id="hire-department-help" class="field-help">También puedes usar departamentos inactivos en esta simulación.</p>
                <p v-if="errors.hireDepartmentId" id="hire-department-error" class="field-error">{{ errors.hireDepartmentId }}</p>
              </div>
              <FieldInput id="hire-salary" v-model="adjustment.hireAnnualGrossSalary" label="Salario bruto anual al 100 %" inputmode="decimal" required :error="errors.hireAnnualGrossSalary" />
              <FieldInput id="hire-supplements" v-model="adjustment.hireAnnualSalarySupplements" label="Complementos anuales al 100 %" inputmode="decimal" required :error="errors.hireAnnualSalarySupplements" />
              <FieldInput id="hire-workload" v-model="adjustment.hireWorkloadPercentage" label="Jornada (%)" inputmode="decimal" required :error="errors.hireWorkloadPercentage" />
              <div v-if="departmentsError" class="field-wide notice notice-error" role="alert"><p>{{ departmentsError }}</p><button type="button" class="button button-secondary" :disabled="departmentsLoading" @click="loadDepartments">Volver a cargar departamentos</button></div>
              <p v-else-if="!departmentsLoading && !departments.length" class="field-wide notice">No hay departamentos disponibles para una contratación simulada.</p>
            </template>
          </div>
          <button type="submit" class="button button-primary" :disabled="busy || (adjustment.adjustmentType === 'HIRE' && (departmentsLoading || !departments.length))">{{ adding ? 'Añadiendo ajuste…' : 'Añadir ajuste' }}</button>
        </fieldset>
      </form>

      <h2>Resultado de la simulación</h2>
      <p class="page-description">El cálculo utiliza los ajustes guardados. Al añadir o eliminar un ajuste tendrás que calcular de nuevo.</p>
      <p v-if="calculationError" class="notice notice-error" role="alert">{{ calculationError }}</p>
      <div class="form-actions scenario-calculate"><button type="button" class="button button-primary" :disabled="busy" @click="calculate">{{ calculating ? 'Calculando…' : 'Calcular escenario' }}</button></div>
      <template v-if="calculation">
        <dl class="metric-grid" aria-live="polite">
          <div class="panel metric"><dt>Coste anual simulado</dt><dd>{{ formatMoney(calculation.totalAnnualCost) }}</dd></div>
          <div class="panel metric"><dt>Diferencia respecto al presupuesto</dt><dd>{{ Number(calculation.difference) > 0 ? '+' : '' }}{{ formatMoney(calculation.difference) }}</dd></div>
          <div class="panel metric"><dt>Límite anual</dt><dd>{{ formatMoney(calculation.annualCostLimit) }}</dd></div>
          <div class="panel metric"><dt>Margen disponible</dt><dd :class="{ 'negative-amount': Number(calculation.margin) < 0 }">{{ formatMoney(calculation.margin) }}</dd></div>
        </dl>
        <CostBreakdown :budget-year="calculation.budgetYear" :departments="calculation.departments" :monthly-costs="calculation.monthlyCosts" :total-annual-cost="calculation.totalAnnualCost" total-label="Total del escenario" />
      </template>
    </template>
    <div class="page-actions"><button type="button" class="button button-secondary" :disabled="writing" @click="returnToList">Volver</button></div>
  </section>
</template>
