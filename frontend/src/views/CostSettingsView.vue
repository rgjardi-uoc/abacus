<script setup>
import { nextTick, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import FieldInput from '../components/FieldInput.vue'
import { auth } from '../auth/session.js'
import { errorText } from '../auth/api.js'
import { contributionErrors, formatCreatedAt } from '../budget/forms.js'
import { normalizeDecimal } from '../workforce/forms.js'

const settings = ref(null)
const loading = ref(true)
const saving = ref(false)
const errorMessage = ref('')
const successMessage = ref('')
const errors = ref({})
const form = reactive({ employerContributionPercentage: '' })
let requestVersion = 0

async function load() {
  const version = ++requestVersion
  loading.value = true
  errorMessage.value = ''
  try {
    const data = await auth.authorizedRequest('/api/admin/cost-settings')
    if (version !== requestVersion) return
    settings.value = data
    form.employerContributionPercentage = String(data.employerContributionPercentage)
  } catch (error) {
    if (version === requestVersion) errorMessage.value = errorText(error)
  } finally { if (version === requestVersion) loading.value = false }
}

async function save() {
  if (saving.value) return
  const version = ++requestVersion
  errors.value = contributionErrors(form)
  errorMessage.value = ''
  successMessage.value = ''
  if (Object.keys(errors.value).length) {
    await nextTick()
    if (version === requestVersion) document.querySelector('[aria-invalid="true"]')?.focus()
    return
  }
  saving.value = true
  try {
    const data = await auth.authorizedRequest('/api/admin/cost-settings', { method: 'PUT', body: { employerContributionPercentage: normalizeDecimal(form.employerContributionPercentage) } })
    if (version !== requestVersion) return
    settings.value = data
    form.employerContributionPercentage = String(data.employerContributionPercentage)
    successMessage.value = 'La cotización empresarial se ha guardado. Se aplicará a las estimaciones actuales y a los nuevos presupuestos.'
  } catch (error) {
    if (version !== requestVersion) return
    errorMessage.value = errorText(error)
    errors.value = error.fieldErrors ?? {}
  } finally { if (version === requestVersion) saving.value = false }
}

onMounted(load)
onBeforeUnmount(() => { requestVersion += 1 })
</script>

<template>
  <section aria-labelledby="cost-settings-title">
    <p class="eyebrow">Administración</p><h1 id="cost-settings-title">Configuración de costes</h1>
    <p class="page-description">Define la cotización empresarial estimada para la planificación. Los presupuestos existentes conservan el porcentaje con el que se crearon.</p>
    <p v-if="loading" class="notice" role="status">Cargando configuración…</p>
    <p v-if="errorMessage" class="notice notice-error" role="alert">{{ errorMessage }}</p>
    <p v-if="successMessage" class="notice notice-success" role="status">{{ successMessage }}</p>
    <form v-if="settings && !loading" class="panel edit-panel cost-settings-form" novalidate :aria-busy="saving" @submit.prevent="save">
      <fieldset :disabled="saving">
        <legend class="sr-only">Cotización empresarial</legend>
        <FieldInput id="employer-contribution" v-model="form.employerContributionPercentage" label="Cotización empresarial estimada (%)" inputmode="decimal" required hint="Entre el 0 % y el 100 %, con un máximo de dos decimales." :error="errors.employerContributionPercentage" />
        <p class="muted">Última actualización: {{ formatCreatedAt(settings.updatedAt) }}.</p>
        <button type="submit" class="button button-primary" :disabled="saving">{{ saving ? 'Guardando…' : 'Guardar cotización' }}</button>
      </fieldset>
    </form>
    <button v-if="!settings && !loading" class="button button-secondary" @click="load">Volver a cargar</button>
  </section>
</template>
