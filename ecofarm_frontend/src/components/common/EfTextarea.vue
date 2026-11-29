<script setup lang="ts">
import { ref, computed } from 'vue'

const props = withDefaults(
  defineProps<{
    modelValue?: string | number
    placeholder?: string
    label?: string
    error?: string
    hint?: string
    disabled?: boolean
    readonly?: boolean
    required?: boolean
    rows?: number
    maxLength?: number
    resize?: 'vertical' | 'horizontal' | 'both' | 'none'
    name?: string
    id?: string
    ariaDescribedBy?: string
  }>(),
  { placeholder: '', disabled: false, readonly: false, required: false, rows: 4, resize: 'vertical' },
)

const emit = defineEmits<{
  (e: 'update:modelValue', value: string | number): void
  (e: 'blur', event: FocusEvent): void
  (e: 'focus', event: FocusEvent): void
  (e: 'input', event: InputEvent): void
  (e: 'change', event: Event): void
}>()

const textareaRef = ref<HTMLTextAreaElement | null>(null)
const localValue = computed({
  get: () => props.modelValue ?? '',
  set: (value) => emit('update:modelValue', value),
})
const focused = ref(false)
const hasError = computed(() => !!props.error)
const inputId = computed(() => props.id ?? `ef-textarea-${Math.random().toString(36).slice(2, 9)}`)
const describedBy = computed(() => {
  const ids: string[] = []
  if (props.error) ids.push(`${inputId.value}-error`)
  if (props.hint) ids.push(`${inputId.value}-hint`)
  if (props.ariaDescribedBy) ids.push(props.ariaDescribedBy)
  return ids.length ? ids.join(' ') : undefined
})

const handleInput = (event: InputEvent) => {
  const target = event.target as HTMLTextAreaElement
  emit('update:modelValue', target.value)
  emit('input', event)
}

const handleBlur = (event: FocusEvent) => {
  focused.value = false
  emit('blur', event)
}

const handleFocus = (event: FocusEvent) => {
  focused.value = true
  emit('focus', event)
}

const handleChange = (event: Event) => {
  emit('change', event)
}
</script>

<template>
  <div class="ef-textarea-wrapper">
    <label v-if="label" :for="inputId" class="ef-label">{{ label }}</label>
    <div class="ef-textarea-group" :class="{ focused, 'has-error': hasError, disabled: disabled, readonly: readonly }">
      <textarea
        ref="textareaRef"
        :id="inputId"
        :value="localValue"
        :placeholder="placeholder"
        :disabled="disabled"
        :readonly="readonly"
        :required="required"
        :rows="rows"
        :maxlength="maxLength"
        :name="name"
        :aria-invalid="hasError"
        :aria-describedby="describedBy"
        :aria-required="required"
        :style="{ resize: resize }"
        :class="[
          'form-control',
          { 'is-invalid': hasError, 'is-valid': !hasError && localValue !== '' },
        ]"
        @input="handleInput"
        @blur="handleBlur"
        @focus="handleFocus"
        @change="handleChange"
      />
    </div>
    <p v-if="error" :id="`${inputId}-error`" class="ef-error" role="alert">{{ error }}</p>
    <p v-else-if="hint" :id="`${inputId}-hint`" class="ef-help">{{ hint }}</p>
    <div v-if="maxLength" class="ef-textarea-counter" :class="{ 'near-limit': String(localValue).length / maxLength > 0.8, 'at-limit': String(localValue).length >= maxLength }">
      {{ String(localValue).length }}/{{ maxLength }}
    </div>
  </div>
</template>

<style scoped>
.ef-textarea-wrapper {
  display: flex;
  flex-direction: column;
  gap: var(--space-1);
  width: 100%;
}

.ef-textarea-group {
  position: relative;
}

.ef-textarea-group:focus-within {
  z-index: 1;
}

.form-control {
  min-height: 84px;
  padding: 9px 11px;
  width: 100%;
  resize: vertical;
}

.ef-error {
  margin: 0;
}

.ef-help {
  margin: 0;
}

.ef-textarea-counter {
  text-align: right;
  font-size: var(--fs-2xs);
  color: var(--color-text-muted);
  font-variant-numeric: tabular-nums;
}

.ef-textarea-counter.near-limit {
  color: var(--color-risk-med);
}

.ef-textarea-counter.at-limit {
  color: var(--color-risk-high);
  font-weight: 600;
}

.disabled .form-control,
.readonly .form-control {
  background: var(--color-surface-muted);
  cursor: not-allowed;
}

/* Reduced motion */
@media (prefers-reduced-motion: reduce) {
  .form-control {
    transition-duration: 0.01ms !important;
  }
}
</style>