<script setup lang="ts">
import { computed } from 'vue'

const props = withDefaults(
  defineProps<{
    modelValue?: boolean
    label?: string
    description?: string
    disabled?: boolean
    required?: boolean
    size?: 'sm' | 'default'
    name?: string
    id?: string
    ariaDescribedBy?: string
  }>(),
  { disabled: false, required: false, size: 'default' },
)

const emit = defineEmits<{
  (e: 'update:modelValue', value: boolean): void
  (e: 'change', value: boolean): void
}>()

const inputId = computed(() => props.id ?? `ef-switch-${Math.random().toString(36).slice(2, 9)}`)
const describedBy = computed(() => {
  const ids: string[] = []
  if (props.description) ids.push(`${inputId.value}-desc`)
  if (props.ariaDescribedBy) ids.push(props.ariaDescribedBy)
  return ids.length ? ids.join(' ') : undefined
})

const switchClass = computed(() => {
  return props.size === 'sm' ? 'switch-btn--sm' : ''
})

const handleChange = (event: Event) => {
  const target = event.target as HTMLInputElement
  emit('update:modelValue', target.checked)
  emit('change', target.checked)
}

const handleKeyDown = (event: KeyboardEvent) => {
  if (event.key === 'Enter' || event.key === ' ') {
    event.preventDefault()
    emit('update:modelValue', !props.modelValue)
    emit('change', !props.modelValue)
  }
}
</script>

<template>
  <div class="ef-switch-wrapper" :class="{ disabled: disabled }">
    <label class="ef-switch-label" :for="inputId">
      <span class="ef-switch-track">
        <input
          :id="inputId"
          type="checkbox"
          class="switch-btn"
          :class="switchClass"
          :checked="modelValue"
          :disabled="disabled"
          :required="required"
          :name="name"
          :aria-describedby="describedBy"
          :aria-checked="modelValue"
          @change="handleChange"
          @keydown="handleKeyDown"
        />
      </span>
      <span class="ef-switch-content">
        <span v-if="label" class="ef-switch__label">{{ label }}</span>
        <span v-if="description" :id="`${inputId}-desc`" class="ef-switch__description">{{ description }}</span>
      </span>
    </label>
  </div>
</template>

<style scoped>
.ef-switch-wrapper {
  display: inline-flex;
  align-items: flex-start;
  gap: var(--space-3);
}

.ef-switch-wrapper.disabled {
  opacity: 0.5;
  cursor: not-allowed;
}

.ef-switch-label {
  display: flex;
  align-items: flex-start;
  gap: var(--space-3);
  cursor: pointer;
  user-select: none;
}

.ef-switch-track {
  flex-shrink: 0;
  margin-top: 2px;
}

.switch-btn {
  position: relative;
  width: 42px;
  height: 24px;
  border-radius: var(--radius-full);
  background: var(--color-border-strong);
  border: none;
  appearance: none;
  cursor: pointer;
  transition: background-color var(--transition-fast);
  flex-shrink: 0;
}

.switch-btn:focus-visible {
  outline: var(--focus-ring);
  outline-offset: var(--focus-ring-offset);
}

.switch-btn::after {
  content: '';
  position: absolute;
  top: 3px;
  left: 3px;
  width: 18px;
  height: 18px;
  border-radius: 50%;
  background: #FFFFFF;
  box-shadow: var(--shadow-sm);
  transition: transform var(--transition-fast);
}

.switch-btn:checked {
  background: var(--color-risk-low-hover);
}

.switch-btn:checked::after {
  transform: translateX(18px);
}

.switch-btn:disabled {
  cursor: not-allowed;
  opacity: 0.5;
}

.ef-switch-content {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.ef-switch__label {
  font-size: var(--fs-base);
  font-weight: 500;
  color: var(--color-text-primary);
  line-height: 1.3;
}

.ef-switch__description {
  font-size: var(--fs-xs);
  color: var(--color-text-muted);
  line-height: 1.4;
}

/* Small size */
.switch-btn--sm {
  width: 34px;
  height: 20px;
}

.switch-btn--sm::after {
  top: 2px;
  left: 2px;
  width: 16px;
  height: 16px;
}

.switch-btn--sm:checked::after {
  transform: translateX(14px);
}

/* Reduced motion */
@media (prefers-reduced-motion: reduce) {
  .switch-btn,
  .switch-btn::after {
    transition-duration: 0.01ms !important;
  }
}

/* Print */
@media print {
  .ef-switch-wrapper {
    -webkit-print-color-adjust: exact;
    print-color-adjust: exact;
  }
}
</style>