<script setup>
import { computed } from 'vue'

defineOptions({ inheritAttrs: false })
const props = defineProps({
  id: { type: String, required: true }, label: { type: String, required: true },
  type: { type: String, default: 'text' }, error: { type: String, default: '' }, hint: { type: String, default: '' },
})
const model = defineModel({ type: String, default: '' })
const description = computed(() => [props.error && `${props.id}-error`, props.hint && `${props.id}-help`].filter(Boolean).join(' ') || undefined)
</script>

<template>
  <div class="field">
    <label :for="id">{{ label }}</label>
    <input :id="id" v-model="model" :type="type" v-bind="$attrs" :aria-invalid="!!error" :aria-describedby="description" />
    <p v-if="hint" :id="`${id}-help`" class="field-help">{{ hint }}</p>
    <p v-if="error" :id="`${id}-error`" class="field-error">{{ error }}</p>
  </div>
</template>
