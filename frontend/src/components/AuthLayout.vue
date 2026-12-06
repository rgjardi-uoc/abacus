<script setup>
defineProps({ title: { type: String, required: true }, description: { type: String, default: '' } })
</script>

<template>
  <div class="auth-layout">
    <section class="auth-intro" aria-label="Acerca de Abacus">
      <p class="eyebrow">Planificación de personal</p>
      <h1>Abacus</h1>
      <p>El espacio para preparar los costes de tu plantilla.</p>
    </section>
    <section class="panel auth-card" aria-labelledby="auth-title">
      <h2 id="auth-title">{{ title }}</h2>
      <p v-if="description" class="muted auth-description">{{ description }}</p>
      <slot />
    </section>
  </div>
</template>
