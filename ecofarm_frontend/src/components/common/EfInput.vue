<script setup lang="ts">
import { ref, computed } from 'vue'

const props = withDefaults(
  defineProps<{
    modelValue?: string | number
    type?: string
    placeholder?: string
    label?: string
    error?: string
    hint?: string
    disabled?: boolean
    readonly?: boolean
    required?: boolean
    autocomplete?: string
    size?: 'sm' | 'default'
    iconLeft?: string
    iconRight?: string
    clearable?: boolean
    maxLength?: number
    name?: string
    id?: string
    ariaDescribedBy?: string
  }>(),
  { type: 'text', disabled: false, readonly: false, required: false, size: 'default', clearable: false },
)

const emit = defineEmits<{
  (e: 'update:modelValue', value: string | number): void
  (e: 'blur', event: FocusEvent): void
  (e: 'focus', event: FocusEvent): void
  (e: 'input', event: InputEvent): void
  (e: 'change', event: Event): void
  (e: 'clear'): void
}>()

const inputRef = ref<HTMLInputElement | null>(null)
const localValue = computed({
  get: () => props.modelValue ?? '',
  set: (value) => emit('update:modelValue', value),
})
const focused = ref(false)
const hasError = computed(() => !!props.error)
const showClear = computed(() => props.clearable && localValue.value && !props.disabled && !props.readonly && focused.value)
const inputId = computed(() => props.id ?? `ef-input-${Math.random().toString(36).slice(2, 9)}`)
const describedBy = computed(() => {
  const ids: string[] = []
  if (props.error) ids.push(`${inputId.value}-error`)
  if (props.hint) ids.push(`${inputId.value}-hint`)
  if (props.ariaDescribedBy) ids.push(props.ariaDescribedBy)
  return ids.length ? ids.join(' ') : undefined
})

const handleInput = (event: InputEvent) => {
  const target = event.target as HTMLInputElement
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

const handleClear = () => {
  emit('update:modelValue', '')
  emit('clear')
  inputRef.value?.focus()
}
</script>

<template>
  <div class="ef-input-wrapper">
    <label v-if="label" :for="inputId" class="ef-label">{{ label }}</label>
    <div class="ef-input-group" :class="{ 'has-icon-left': iconLeft, 'has-icon-right': iconRight || showClear, focused, 'has-error': hasError, disabled: disabled, readonly: readonly }">
      <svg v-if="iconLeft" class="ef-input-icon ef-input-icon--left" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true">
        <component :is="iconLeft" />
      </svg>
      <input
        ref="inputRef"
        :id="inputId"
        :type="type"
        :value="localValue"
        :placeholder="placeholder"
        :disabled="disabled"
        :readonly="readonly"
        :required="required"
        :autocomplete="autocomplete"
        :maxlength="maxLength"
        :name="name"
        :aria-invalid="hasError"
        :aria-describedby="describedBy"
        :aria-required="required"
        :class="[
          'form-control',
          { 'form-control-sm': size === 'sm', 'is-invalid': hasError, 'is-valid': !hasError && localValue !== '' },
        ]"
        @input="handleInput"
        @blur="handleBlur"
        @focus="handleFocus"
        @change="handleChange"
      />
      <svg v-else-if="iconRight" class="ef-input-icon ef-input-icon--right" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true">
        <component :is="iconRight" />
      </svg>
      <button
        v-if="showClear"
        type="button"
        class="ef-input-icon ef-input-icon--right ef-input-clear"
        @click="handleClear"
        aria-label="Xóa nội dung"
      >
        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true">
          <line x1="18" y1="6" x2="6" y2="18"></line>
          <line x1="6" y1="6" x2="18" y2="18"></line>
        </svg>
      </button>
    </div>
    <p v-if="error" :id="`${inputId}-error`" class="ef-error" role="alert">{{ error }}</p>
    <p v-else-if="hint" :id="`${inputId}-hint`" class="ef-help">{{ hint }}</p>
    <div v-if="maxLength" class="ef-input-counter" :class="{ 'near-limit': String(localValue).length / maxLength > 0.8, 'at-limit': String(localValue).length >= maxLength }">
      {{ String(localValue).length }}/{{ maxLength }}
    </div>
  </div>
</template>

<style scoped>
.ef-input-wrapper {
  display: flex;
  flex-direction: column;
  gap: var(--space-1);
  width: 100%;
}

.ef-input-group {
  position: relative;
  display: flex;
  align-items: center;
}

.ef-input-group:focus-within {
  z-index: 1;
}

.ef-input-icon {
  position: absolute;
  display: flex;
  align-items: center;
  justify-content: center;
  width: 40px;
  height: 40px;
  color: var(--color-text-muted);
  pointer-events: none;
  flex-shrink: 0;
}

.ef-input-icon--left {
  left: 0;
}

.ef-input-icon--right {
  right: 0;
}

.form-control {
  padding-left: 12px;
  padding-right: 12px;
  width: 100%;
}

.has-icon-left .form-control {
  padding-left: 44px;
}

.has-icon-right .form-control {
  padding-right: 44px;
}

.ef-input-clear {
  background: transparent;
  border: none;
  padding: 0;
  cursor: pointer;
  color: var(--color-text-muted);
  transition: color var(--transition-fast);
}

.ef-input-clear:hover {
  color: var(--color-text-primary);
}

.ef-input-clear:focus-visible {
  outline: var(--focus-ring);
  outline-offset: var(--focus-ring-offset);
  border-radius: var(--radius-sm);
}

.ef-error {
  margin: 0;
}

.ef-help {
  margin: 0;
}

.ef-input-counter {
  text-align: right;
  font-size: var(--fs-2xs);
  color: var(--color-text-muted);
  font-variant-numeric: tabular-nums;
}

.ef-input-counter.near-limit {
  color: var(--color-risk-med);
}

.ef-input-counter.at-limit {
  color: var(--color-risk-high);
  font-weight: 600;
}

/* Size variants */
.form-control-sm {
  min-height: 32px !important;
  padding: 6px 9px !important;
  font-size: var(--fs-xs) !important;
  border-radius: var(--radius-sm) !important;
}

.has-icon-left .form-control-sm {
  padding-left: 36px !important;
}

.has-icon-right .form-control-sm {
  padding-right: 36px !important;
}

.ef-input-group:has(.form-control-sm) .ef-input-icon {
  width: 32px;
  height: 32px;
}

/* Disabled/Readonly */
.disabled .form-control,
.readonly .form-control {
  background: var(--color-surface-muted);
  cursor: not-allowed;
}

.disabled .ef-input-icon,
.readonly .ef-input-icon {
  color: var(--color-text-muted);
}

/* Reduced motion */
@media (prefers-reduced-motion: reduce) {
  .form-control {
    transition-duration: 0.01ms !important;
  }
}
</style>