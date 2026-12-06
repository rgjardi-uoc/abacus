<script setup>
import { computed, nextTick, onBeforeUnmount, reactive, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import FieldInput from '../components/FieldInput.vue'
import { auth } from '../auth/session.js'
import { errorText } from '../auth/api.js'
import { employeeErrors, employeePayload, statusLabels } from '../workforce/forms.js'

const route = useRoute()
const router = useRouter()
const editing = computed(() => route.params.id !== undefined)
const employee = ref(null)
const departments = ref([])
const loading = ref(true)
const saving = ref(false)
const loadFailed = ref(false)
const errorMessage = ref('')
const successMessage = ref('')
const errors = ref({})
const emptyForm = () => ({ firstName: '', lastName: '', departmentId: '', jobTitle: '', annualGrossSalary: '', annualSalarySupplements: '0', workloadPercentage: '100', hireDate: '', terminationDate: '' })
const form = reactive(emptyForm())
const departmentOptions = computed(() => departments.value.filter((department) => department.active || department.id === employee.value?.departmentId))
const noActiveDepartments = computed(() => !editing.value && !departments.value.some((department) => department.active))
let requestVersion = 0

function populate(data) {
  employee.value = data
  Object.assign(form, {
    firstName: data.firstName, lastName: data.lastName, departmentId: data.departmentId, jobTitle: data.jobTitle,
    annualGrossSalary: String(data.annualGrossSalary), annualSalarySupplements: String(data.annualSalarySupplements),
    workloadPercentage: String(data.workloadPercentage), hireDate: data.hireDate, terminationDate: data.terminationDate ?? '',
  })
}

async function load() {
  const version = ++requestVersion
  loading.value = true
  loadFailed.value = false
  errorMessage.value = ''
  successMessage.value = ''
  errors.value = {}
  employee.value = null
  Object.assign(form, emptyForm())
  try {
    const [availableDepartments, data] = await Promise.all([
      auth.authorizedRequest('/api/workforce/departments'),
      editing.value ? auth.authorizedRequest(`/api/workforce/employees/${route.params.id}`) : Promise.resolve(null),
    ])
    if (version !== requestVersion) return
    departments.value = availableDepartments
    if (data) populate(data)
    if (route.query.created === '1') successMessage.value = 'El empleado se ha creado correctamente.'
  } catch (error) {
    if (version === requestVersion) {
      errorMessage.value = errorText(error)
      loadFailed.value = true
    }
  } finally {
    if (version === requestVersion) loading.value = false
  }
}

async function save() {
  if (saving.value) return
  errors.value = employeeErrors(form)
  errorMessage.value = ''
  successMessage.value = ''
  if (Object.keys(errors.value).length) {
    await nextTick()
    document.querySelector('[aria-invalid="true"]')?.focus()
    return
  }
  saving.value = true
  const version = requestVersion
  const wasEditing = editing.value
  const employeeId = route.params.id
  try {
    const data = await auth.authorizedRequest(wasEditing ? `/api/workforce/employees/${employeeId}` : '/api/workforce/employees', {
      method: wasEditing ? 'PUT' : 'POST', body: employeePayload(form),
    })
    if (version !== requestVersion) return
    if (wasEditing) {
      populate(data)
      successMessage.value = 'Los datos del empleado se han guardado.'
    } else await router.replace({ name: 'employee-detail', params: { id: data.id }, query: { created: '1' } })
  } catch (error) {
    if (version !== requestVersion) return
    errorMessage.value = errorText(error)
    errors.value = error.fieldErrors ?? {}
    if (error.code === 'DEPARTMENT_INACTIVE') errors.value.departmentId = errorText(error)
  } finally { saving.value = false }
}

watch(() => route.params.id, load, { immediate: true })
onBeforeUnmount(() => { requestVersion += 1 })
</script>

<template>
  <section aria-labelledby="employee-title">
    <RouterLink class="back-link" to="/empleados">Volver al listado de empleados</RouterLink>
    <div class="page-heading">
      <div><p class="eyebrow">Personal</p><h1 id="employee-title">{{ editing ? 'Ficha de empleado' : 'Nuevo empleado' }}</h1></div>
      <span v-if="employee" class="status-badge" :class="{ inactive: employee.status === 'TERMINATED', upcoming: employee.status === 'UPCOMING' }">{{ statusLabels[employee.status] }}</span>
    </div>
    <p class="page-description">{{ employee ? `ID ${employee.id}. ` : '' }}El salario y los complementos se indican como importes brutos anuales para una jornada del 100 %.</p>
    <p v-if="loading" class="notice" role="status">Cargando ficha…</p>
    <p v-if="errorMessage" class="notice notice-error" role="alert">{{ errorMessage }}</p>
    <p v-if="successMessage" class="notice notice-success" role="status">{{ successMessage }}</p>
    <button v-if="loadFailed" class="button button-secondary" @click="load">Volver a cargar</button>
    <div v-else-if="!loading && noActiveDepartments" class="panel empty-panel">
      <h2>Necesitas un departamento activo</h2>
      <p>Antes de incorporar un empleado, crea o activa el departamento al que pertenecerá.</p>
      <RouterLink class="button button-primary" to="/departamentos">Ir a departamentos</RouterLink>
    </div>
    <form v-else-if="!loading" class="panel employee-form" novalidate :aria-busy="saving" @submit.prevent="save">
      <fieldset :disabled="saving">
        <legend class="sr-only">Datos laborales del empleado</legend>
        <h2>Datos del empleado</h2>
        <div class="form-grid employee-fields">
          <FieldInput id="employee-first-name" v-model="form.firstName" label="Nombre" autocomplete="given-name" :maxlength="80" required :error="errors.firstName" />
          <FieldInput id="employee-last-name" v-model="form.lastName" label="Apellidos" autocomplete="family-name" :maxlength="140" required :error="errors.lastName" />
          <div class="field">
            <label for="employee-department">Departamento</label>
            <select id="employee-department" v-model="form.departmentId" required :aria-invalid="!!errors.departmentId"
              :aria-describedby="errors.departmentId ? 'employee-department-error' : undefined">
              <option value="" disabled>Selecciona un departamento</option>
              <option v-for="department in departmentOptions" :key="department.id" :value="department.id">{{ department.name }}{{ department.active ? '' : ' (inactivo; asignación actual)' }}</option>
            </select>
            <p v-if="errors.departmentId" id="employee-department-error" class="field-error">{{ errors.departmentId }}</p>
          </div>
          <FieldInput id="employee-job-title" v-model="form.jobTitle" label="Puesto" :maxlength="100" required :error="errors.jobTitle" />
          <FieldInput id="employee-salary" v-model="form.annualGrossSalary" label="Salario bruto anual (100 %)" inputmode="decimal" placeholder="30000,00" required
            hint="Importe en euros. Usa coma o punto para los decimales, sin separadores de miles." :error="errors.annualGrossSalary" />
          <FieldInput id="employee-supplements" v-model="form.annualSalarySupplements" label="Complementos anuales (100 %)" inputmode="decimal" required
            hint="Importe en euros. Si no tiene complementos, indica 0." :error="errors.annualSalarySupplements" />
          <FieldInput id="employee-workload" v-model="form.workloadPercentage" label="Jornada (%)" inputmode="decimal" required hint="Entre el 0 % y el 100 %, con un máximo de dos decimales." :error="errors.workloadPercentage" />
          <FieldInput id="employee-hire-date" v-model="form.hireDate" label="Fecha de incorporación" type="date" required :error="errors.hireDate" />
          <FieldInput id="employee-termination-date" v-model="form.terminationDate" label="Fecha de baja (opcional)" type="date" :min="form.hireDate || undefined"
            hint="El día de baja se incluye como día activo. La ficha y su historial se conservan." :error="errors.terminationDate" />
        </div>
        <div class="form-actions">
          <button class="button button-primary" :disabled="saving">{{ saving ? 'Guardando…' : editing ? 'Guardar cambios' : 'Guardar empleado' }}</button>
          <button type="button" class="button button-secondary" :disabled="saving" @click="router.push('/empleados')">Cancelar</button>
        </div>
      </fieldset>
    </form>
  </section>
</template>
