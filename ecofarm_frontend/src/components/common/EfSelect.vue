<script setup lang="ts">
import { ref, computed } from 'vue'

interface Option {
  value: string | number
  label: string
  disabled?: boolean
  group?: string
}

const props = withDefaults(
  defineProps<{
    modelValue?: string | number
    options?: Option[]
    placeholder?: string
    label?: string
    error?: string
    hint?: string
    disabled?: boolean
    required?: boolean
    size?: 'sm' | 'default'
    multiple?: boolean
    searchable?: boolean
    clearable?: boolean
    name?: string
    id?: string
    ariaDescribedBy?: string
  }>(),
  { placeholder: 'Chọn...', disabled: false, required: false, size: 'default', multiple: false, searchable: false, clearable: false },
)

const emit = defineEmits<{
  (e: 'update:modelValue', value: string | number | (string | number)[]): void
  (e: 'blur', event: FocusEvent): void
  (e: 'focus', event: FocusEvent): void
  (e: 'change', event: Event): void
}>()

const selectRef = ref<HTMLSelectElement | null>(null)
const focused = ref(false)
const hasError = computed(() => !!props.error)
const showClear = computed(() => props.clearable && props.modelValue !== undefined && props.modelValue !== '' && !props.disabled && focused.value)
const inputId = computed(() => props.id ?? `ef-select-${Math.random().toString(36).slice(2, 9)}`)
const describedBy = computed(() => {
  const ids: string[] = []
  if (props.error) ids.push(`${inputId.value}-error`)
  if (props.hint) ids.push(`${inputId.value}-hint`)
  if (props.ariaDescribedBy) ids.push(props.ariaDescribedBy)
  return ids.length ? ids.join(' ') : undefined
})

const handleChange = (event: Event) => {
  const target = event.target as HTMLSelectElement
  if (props.multiple) {
    const selected = Array.from(target.selectedOptions).map((opt) => opt.value)
    emit('update:modelValue', selected)
  } else {
    emit('update:modelValue', target.value)
  }
  emit('change', event)
}

const handleBlur = (event: FocusEvent) => {
  focused.value = false
  emit('blur', event)
}

const handleFocus = (event: FocusEvent) => {
  focused.value = true
  emit('focus', event)
}

const handleClear = () => {
  emit('update:modelValue', props.multiple ? [] : '')
  selectRef.value?.focus()
}

const isSelected = (option: Option): boolean => {
  if (props.multiple && Array.isArray(props.modelValue)) {
    return props.modelValue.includes(option.value)
  }
  return props.modelValue === option.value
}
</script>

<template>
  <div class="ef-select-wrapper">
    <label v-if="label" :for="inputId" class="ef-label">{{ label }}</label>
    <div class="ef-select-group" :class="{ focused, 'has-error': hasError, disabled: disabled }">
      <select
        ref="selectRef"
        :id="inputId"
        :value="modelValue"
        :disabled="disabled"
        :required="required"
        :multiple="multiple"
        :name="name"
        :aria-invalid="hasError"
        :aria-describedby="describedBy"
        :aria-required="required"
        :class="[
          'form-select',
          { 'form-select-sm': size === 'sm', 'is-invalid': hasError, 'is-valid': !hasError && modelValue !== undefined && modelValue !== '' },
        ]"
        @change="handleChange"
        @blur="handleBlur"
        @focus="handleFocus"
      >
        <option v-if="!multiple && !required" value="" disabled selected hidden>{{ placeholder }}</option>
        <optgroup v-for="group in groupedOptions" :key="group.name" :label="group.name">
          <option
            v-for="option in group.options"
            :key="option.value"
            :value="option.value"
            :disabled="option.disabled"
            :selected="isSelected(option)"
          >
            {{ option.label }}
          </option>
        </optgroup>
        <option
          v-for="option in ungroupedOptions"
          :key="option.value"
          :value="option.value"
          :disabled="option.disabled"
          :selected="isSelected(option)"
        >
          {{ option.label }}
        </option>
      </select>
      <button
        v-if="showClear"
        type="button"
        class="ef-select-clear"
        @click="handleClear"
        aria-label="Xóa lựa chọn"
      >
        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true">
          <line x1="18" y1="6" x2="6" y2="18"></line>
          <line x1="6" y1="6" x2="18" y2="18"></line>
        </svg>
      </button>
      <div class="ef-select-arrow" aria-hidden="true">
        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
          <polyline points="6 9 12 15 18 9"></polyline>
        </svg>
      </div>
    </div>
    <p v-if="error" :id="`${inputId}-error`" class="ef-error" role="alert">{{ error }}</p>
    <p v-else-if="hint" :id="`${inputId}-hint`" class="ef-help">{{ hint }}</p>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'

const groupedOptions = computed(() => {
  if (!props.options) return []
  const groups: Record<string, Option[]> = {}
  const ungrouped: Option[] = []
  for (const opt of props.options) {
    if (opt.group) {
      if (!groups[opt.group]) groups[opt.group] = []
      groups[opt.group].push(opt)
    } else {
      ungrouped.push(opt)
    }
  }
  return Object.entries(groups).map(([name, options]) => ({ name, options }))
})

const ungroupedOptions = computed(() => {
  if (!props.options) return []
  return props.options.filter((opt) => !opt.group)
})
</script>

<style scoped>
.ef-select-wrapper {
  display: flex;
  flex-direction: column;
  gap: var(--space-1);
  width: 100%;
}

.ef-select-group {
  position: relative;
  display: flex;
  align-items: center;
}

.ef-select-group:focus-within {
  z-index: 1;
}

.form-select {
  appearance: none;
  padding-right: 40px;
  width: 100%;
  background-image: none;
}

.ef-select-arrow {
  position: absolute;
  right: 10px;
  display: flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  color: var(--color-text-muted);
  pointer-events: none;
  flex-shrink: 0;
}

.ef-select-clear {
  position: absolute;
  right: 40px;
  display: flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  background: transparent;
  border: none;
  padding: 0;
  cursor: pointer;
  color: var(--color-text-muted);
  transition: color var(--transition-fast);
  flex-shrink: 0;
}

.ef-select-clear:hover {
  color: var(--color-text-primary);
}

.ef-select-clear:focus-visible {
  outline: var(--focus-ring);
  outline-offset: var(--focus-ring-offset);
  border-radius: var(--radius-sm);
}

.form-select-sm {
  min-height: 32px !important;
  padding: 6px 36px 6px 9px !important;
  font-size: var(--fs-xs) !important;
  border-radius: var(--radius-sm) !important;
}

.ef-select-group:has(.form-select-sm) .ef-select-arrow,
.ef-select-group:has(.form-select-sm) .ef-select-clear {
  width: 28px;
  height: 28px;
}

.disabled .form-select {
  background: var(--color-surface-muted);
  cursor: not-allowed;
}

.disabled .ef-select-arrow,
.disabled .ef-select-clear {
  color: var(--color-text-muted);
}

/* Reduced motion */
@media (prefers-reduced-motion: reduce) {
  .form-select {
    transition-duration: 0.01ms !important;
  }
}
</style>