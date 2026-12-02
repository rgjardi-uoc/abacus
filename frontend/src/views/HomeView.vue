<script setup>
import { auth } from '../auth/session.js'
import { roleLabel } from '../auth/validation.js'
</script>

<template>
  <section v-if="auth.state.user" aria-labelledby="home-title">
    <p class="eyebrow">Tu espacio de trabajo</p>
    <h1 id="home-title">Hola, {{ auth.state.user.fullName }}</h1>
    <p class="page-description">Bienvenido a Abacus, tu espacio para la planificación de personal.</p>
    <p v-if="auth.state.notice" class="notice" role="status">{{ auth.state.notice }}</p>
    <div class="panel account-panel">
      <h2>Tu cuenta</h2>
      <dl class="account-details">
        <div><dt>Nombre y apellidos</dt><dd>{{ auth.state.user.fullName }}</dd></div>
        <div><dt>Correo electrónico</dt><dd>{{ auth.state.user.email }}</dd></div>
        <div v-if="auth.state.user.username"><dt>Usuario</dt><dd>{{ auth.state.user.username }}</dd></div>
        <div><dt>Perfil</dt><dd>{{ roleLabel(auth.state.user.role) }}</dd></div>
      </dl>
    </div>
  </section>
</template>
