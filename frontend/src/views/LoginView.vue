<script setup>
import { nextTick, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import AuthLayout from '../components/AuthLayout.vue'
import { auth } from '../auth/session.js'
import { errorText } from '../auth/api.js'

const route = useRoute()
const router = useRouter()
const form = reactive({ identifier: typeof route.query.email === 'string' ? route.query.email : '', password: '' })
const errors = ref({})
const errorMessage = ref('')
const submitting = ref(false)
const showPassword = ref(false)

function openRegistration() {
  if (submitting.value) return
  Object.assign(form, { identifier: '', password: '' })
  errors.value = {}
  errorMessage.value = ''
  showPassword.value = false
  router.push({ name: 'register' })
}

async function submit() {
  if (submitting.value) return
  errors.value = {}
  errorMessage.value = ''
  if (!form.identifier.trim()) errors.value.identifier = 'Introduce tu correo electrónico o nombre de usuario.'
  if (!form.password) errors.value.password = 'Introduce tu contraseña.'
  if (Object.keys(errors.value).length) {
    await nextTick()
    document.querySelector('[aria-invalid="true"]')?.focus()
    return
  }
  submitting.value = true
  try {
    await auth.login(form.identifier.trim(), form.password)
    form.password = ''
    await router.replace({ name: 'home' })
  } catch (error) {
    errorMessage.value = errorText(error)
    errors.value = error.fieldErrors ?? {}
  } finally { submitting.value = false }
}
</script>

<template>
  <AuthLayout title="Iniciar sesión" description="Accede a tu espacio de trabajo.">
    <p v-if="route.query.registered === '1'" class="notice notice-success" role="status">Tu cuenta está creada. Ya puedes iniciar sesión.</p>
    <p v-if="auth.state.notice" class="notice" role="status">{{ auth.state.notice }}</p>
    <p v-if="errorMessage" class="notice notice-error" role="alert">{{ errorMessage }}</p>
    <form novalidate :aria-busy="submitting" @submit.prevent="submit">
      <div class="field">
        <label for="identifier">Correo electrónico o usuario</label>
        <input id="identifier" v-model="form.identifier" autocomplete="username" required
          :aria-invalid="!!errors.identifier" :aria-describedby="errors.identifier ? 'identifier-error' : undefined" />
        <p v-if="errors.identifier" id="identifier-error" class="field-error">{{ errors.identifier }}</p>
      </div>
      <div class="field">
        <label for="password">Contraseña</label>
        <div class="password-field">
          <input id="password" v-model="form.password" :type="showPassword ? 'text' : 'password'" autocomplete="current-password"
            required :aria-invalid="!!errors.password" :aria-describedby="errors.password ? 'password-error' : undefined" />
          <button type="button" class="password-toggle" :aria-pressed="showPassword" @click="showPassword = !showPassword">
            {{ showPassword ? 'Ocultar' : 'Mostrar' }}<span class="sr-only"> contraseña</span>
          </button>
        </div>
        <p v-if="errors.password" id="password-error" class="field-error">{{ errors.password }}</p>
      </div>
      <button type="submit" class="button button-primary button-full" :disabled="submitting">{{ submitting ? 'Accediendo…' : 'Entrar' }}</button>
    </form>
    <div class="auth-switch"><button type="button" class="button button-secondary" :disabled="submitting" @click="openRegistration">Crear cuenta</button></div>
  </AuthLayout>
</template>
