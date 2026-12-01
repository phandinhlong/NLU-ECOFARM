<script setup lang="ts">
import { computed } from 'vue'

type Variant = 'primary' | 'navy' | 'danger' | 'success' | 'outline' | 'ghost'
type Size = 'sm' | 'default' | 'lg'

const props = withDefaults(
  defineProps<{
    variant?: Variant
    size?: Size
    disabled?: boolean
    loading?: boolean
    type?: 'button' | 'submit' | 'reset'
    href?: string
    iconLeft?: string
    iconRight?: string
    fullWidth?: boolean
  }>(),
  { variant: 'primary', size: 'default', disabled: false, loading: false, type: 'button', fullWidth: false },
)

const emit = defineEmits<{
  (e: 'click', event: MouseEvent): void
}>()

const variantClass = computed(() => {
  switch (props.variant) {
    case 'primary':
      return 'btn-primary'
    case 'navy':
      return 'btn-navy'
    case 'danger':
      return 'btn-danger'
    case 'success':
      return 'btn-success'
    case 'outline':
      return 'btn-outline-primary'
    case 'ghost':
      return 'btn-ghost'
    default:
      return 'btn-primary'
  }
})

const sizeClass = computed(() => {
  switch (props.size) {
    case 'sm':
      return 'btn-sm'
    case 'lg':
      return 'btn-lg'
    default:
      return ''
  }
})

const isLink = computed(() => !!props.href)

const handleClick = (event: MouseEvent) => {
  if (props.disabled || props.loading) {
    event.preventDefault()
    event.stopPropagation()
    return
  }
  emit('click', event)
}
</script>

<template>
  <a
    v-if="isLink"
    :href="href"
    :class="['btn', variantClass, sizeClass, { 'btn-full': fullWidth, 'is-disabled': disabled, 'is-loading': loading }]"
    :aria-disabled="disabled || loading"
    :aria-busy="loading"
    @click="handleClick"
    role="button"
    tabindex="0"
  >
    <span v-if="loading" class="spinner-border spinner-border-sm me-2" aria-hidden="true" />
    <svg v-else-if="iconLeft" class="me-2" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true">
      <component :is="iconLeft" />
    </svg>
    <slot />
    <svg v-else-if="iconRight" class="ms-2" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true">
      <component :is="iconRight" />
    </svg>
  </a>

  <button
    v-else
    :type="type"
    :class="['btn', variantClass, sizeClass, { 'btn-full': fullWidth, 'is-disabled': disabled, 'is-loading': loading }]"
    :disabled="disabled || loading"
    :aria-disabled="disabled || loading"
    :aria-busy="loading"
    @click="handleClick"
  >
    <span v-if="loading" class="spinner-border spinner-border-sm me-2" aria-hidden="true" />
    <svg v-else-if="iconLeft" class="me-2" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true">
      <component :is="iconLeft" />
    </svg>
    <slot />
    <svg v-else-if="iconRight" class="ms-2" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true">
      <component :is="iconRight" />
    </svg>
  </button>
</template>

<style scoped>
.btn-full {
  width: 100%;
}

.is-disabled,
.is-loading {
  opacity: 0.55;
  cursor: not-allowed;
}

/* Navy variant */
.btn-navy {
  --bs-btn-bg: var(--color-primary-navy);
  --bs-btn-border-color: var(--color-primary-navy);
  --bs-btn-color: var(--color-text-inverse);
  --bs-btn-hover-bg: var(--color-primary-navy-light);
  --bs-btn-hover-border-color: var(--color-primary-navy-light);
  --bs-btn-hover-color: var(--color-text-inverse);
  --bs-btn-active-bg: var(--color-primary-navy-dark);
  --bs-btn-active-border-color: var(--color-primary-navy-dark);
  --bs-btn-active-color: var(--color-text-inverse);
  --bs-btn-disabled-bg: var(--color-surface-muted);
  --bs-btn-disabled-border-color: var(--color-border);
  --bs-btn-disabled-color: var(--color-text-muted);
}

/* Ghost variant */
.btn-ghost {
  --bs-btn-bg: transparent;
  --bs-btn-border-color: transparent;
  --bs-btn-color: var(--color-text-secondary);
  --bs-btn-hover-bg: var(--color-surface-muted);
  --bs-btn-hover-border-color: transparent;
  --bs-btn-hover-color: var(--color-text-primary);
  --bs-btn-active-bg: var(--color-border);
  --bs-btn-active-border-color: transparent;
  --bs-btn-active-color: var(--color-text-primary);
  --bs-btn-disabled-bg: transparent;
  --bs-btn-disabled-border-color: transparent;
  --bs-btn-disabled-color: var(--color-text-muted);
}

.spinner-border {
  display: inline-block;
  width: 1rem;
  height: 1rem;
  vertical-align: -0.125em;
  border: 2px solid currentColor;
  border-right-color: transparent;
  border-radius: 50%;
  animation: spinner-border 0.75s linear infinite;
}

.spinner-border-sm {
  width: 0.875rem;
  height: 0.875rem;
  border-width: 1.5px;
}

@keyframes spinner-border {
  to {
    transform: rotate(360deg);
  }
}

@media (prefers-reduced-motion: reduce) {
  .spinner-border {
    animation-duration: 0.01ms !important;
  }
}
</style>