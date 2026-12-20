<script setup>
import { nextTick, onBeforeUnmount, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import AuthLayout from '../components/AuthLayout.vue'
import { errorText, request } from '../auth/api.js'
import { passwordError, profileErrors } from '../auth/validation.js'

const router = useRouter()
const form = reactive({ fullName: '', email: '', password: '', confirmation: '' })
const errors = ref({})
const errorMessage = ref('')
const submitting = ref(false)
const showPassword = ref(false)
let active = true

function clearForm() {
  Object.assign(form, { fullName: '', email: '', password: '', confirmation: '' })
  errors.value = {}
  errorMessage.value = ''
  showPassword.value = false
}

function goBack() {
  if (submitting.value) return
  clearForm()
  router.push({ name: 'login' })
}

async function submit() {
  if (submitting.value) return
  errors.value = profileErrors(form)
  errorMessage.value = ''
  const invalidPassword = passwordError(form.password)
  if (invalidPassword) errors.value.password = invalidPassword
  if (form.password !== form.confirmation) errors.value.confirmation = 'Las contraseñas no coinciden.'
  if (Object.keys(errors.value).length) {
    await nextTick()
    document.querySelector('[aria-invalid="true"]')?.focus()
    return
  }
  submitting.value = true
  try {
    const email = form.email.trim().toLowerCase()
    await request('/api/users/register', { method: 'POST', body: { fullName: form.fullName.trim(), email, password: form.password } })
    if (!active) return
    form.password = ''
    form.confirmation = ''
    await router.replace({ name: 'login', query: { email, registered: '1' } })
  } catch (error) {
    if (!active) return
    errorMessage.value = errorText(error)
    errors.value = error.fieldErrors ?? {}
    if (error.code === 'EMAIL_ALREADY_EXISTS') errors.value.email = errorText(error)
  } finally { if (active) submitting.value = false }
}

onBeforeUnmount(() => { active = false; clearForm() })
</script>

<template>
  <AuthLayout title="Crear cuenta" description="Regístrate para trabajar con tu equipo de Recursos Humanos.">
    <p v-if="errorMessage" class="notice notice-error" role="alert">{{ errorMessage }}</p>
    <form novalidate :aria-busy="submitting" @submit.prevent="submit">
      <div class="field">
        <label for="full-name">Nombre y apellidos</label>
        <input id="full-name" v-model="form.fullName" autocomplete="name" maxlength="120" required
          :aria-invalid="!!errors.fullName" :aria-describedby="errors.fullName ? 'name-error' : undefined" />
        <p v-if="errors.fullName" id="name-error" class="field-error">{{ errors.fullName }}</p>
      </div>
      <div class="field">
        <label for="email">Correo electrónico</label>
        <input id="email" v-model="form.email" type="email" autocomplete="email" maxlength="180" required
          :aria-invalid="!!errors.email" :aria-describedby="errors.email ? 'email-error' : undefined" />
        <p v-if="errors.email" id="email-error" class="field-error">{{ errors.email }}</p>
      </div>
      <div class="field">
        <label for="new-password">Contraseña</label>
        <div class="password-field">
          <input id="new-password" v-model="form.password" :type="showPassword ? 'text' : 'password'" autocomplete="new-password"
            required :aria-invalid="!!errors.password" :aria-describedby="errors.password ? 'new-password-error password-help' : 'password-help'" />
          <button type="button" class="password-toggle" :aria-pressed="showPassword" @click="showPassword = !showPassword">
            {{ showPassword ? 'Ocultar' : 'Mostrar' }}<span class="sr-only"> contraseña</span>
          </button>
        </div>
        <p id="password-help" class="field-help">Al menos 8 caracteres. Las contraseñas muy largas pueden superar el límite si incluyen acentos o símbolos.</p>
        <p v-if="errors.password" id="new-password-error" class="field-error">{{ errors.password }}</p>
      </div>
      <div class="field">
        <label for="confirmation">Repetir contraseña</label>
        <input id="confirmation" v-model="form.confirmation" :type="showPassword ? 'text' : 'password'" autocomplete="new-password"
          required :aria-invalid="!!errors.confirmation" :aria-describedby="errors.confirmation ? 'confirmation-error' : undefined" />
        <p v-if="errors.confirmation" id="confirmation-error" class="field-error">{{ errors.confirmation }}</p>
      </div>
      <button type="submit" class="button button-primary button-full" :disabled="submitting">{{ submitting ? 'Creando cuenta…' : 'Crear cuenta' }}</button>
    </form>
    <div class="page-actions">
      <button type="button" class="button button-secondary" :disabled="submitting" @click="goBack">Volver</button>
    </div>
  </AuthLayout>
</template>
