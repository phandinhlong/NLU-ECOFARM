<script setup lang="ts">
import { computed } from 'vue'

type Variant = 'error' | 'warning' | 'info' | 'success'

const props = withDefaults(
  defineProps<{
    variant?: Variant
    title?: string
    message?: string
    dismissible?: boolean
    showIcon?: boolean
    actionLabel?: string
    actionVariant?: 'primary' | 'ghost'
  }>(),
  { variant: 'info', dismissible: false, showIcon: true, actionVariant: 'ghost' },
)

const emit = defineEmits<{
  (e: 'dismiss'): void
  (e: 'action'): void
}>()

const variantClass = computed(() => {
  return `alert-banner--${props.variant}`
})

const variantIcon = computed(() => {
  switch (props.variant) {
    case 'error':
      return 'alert-circle'
    case 'warning':
      return 'alert-triangle'
    case 'success':
      return 'check-circle'
    default:
      return 'info'
  }
})

const handleDismiss = () => {
  emit('dismiss')
}

const handleAction = () => {
  emit('action')
}
</script>

<template>
  <div
    :class="[
      'alert-banner',
      variantClass,
      { 'alert-banner--dismissible': dismissible },
    ]"
    role="alert"
    :aria-live="variant === 'error' ? 'assertive' : 'polite'"
  >
    <div class="alert-banner__icon" v-if="showIcon" aria-hidden="true">
      <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
        <component :is="variantIcon" />
      </svg>
    </div>

    <div class="alert-banner__content" :class="{ 'has-title': title }">
      <h4 v-if="title" class="alert-banner__title">{{ title }}</h4>
      <p v-if="message" class="alert-banner__message" v-html="message" />
      <slot v-else />
    </div>

    <div class="alert-banner__actions" v-if="actionLabel || $slots.action">
      <button
        v-if="actionLabel"
        type="button"
        class="btn"
        :class="[`btn-${actionVariant}`, 'btn-sm']"
        @click="handleAction"
      >
        {{ actionLabel }}
      </button>
      <slot name="action" />
    </div>

    <button
      v-if="dismissible"
      type="button"
      class="alert-banner__close btn-ghost"
      @click="handleDismiss"
      aria-label="Đóng thông báo"
    >
      <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true">
        <line x1="18" y1="6" x2="6" y2="18"></line>
        <line x1="6" y1="6" x2="18" y2="18"></line>
      </svg>
    </button>
  </div>
</template>

<script setup lang="ts">
const alertCircle = {
  template: `
    <circle cx="12" cy="12" r="10" />
    <line x1="12" y1="8" x2="12" y2="12" />
    <line x1="12" y1="16" x2="12.01" y2="16" />
  `,
}

const alertTriangle = {
  template: `
    <path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z" />
    <line x1="12" y1="9" x2="12" y2="13" />
    <line x1="12" y1="17" x2="12.01" y2="17" />
  `,
}

const checkCircle = {
  template: `
    <path d="M22 11.08V12a10 10 0 1 1-5.93-9.14" />
    <polyline points="22 4 12 14.01 9 11.01" />
  `,
}

const info = {
  template: `
    <circle cx="12" cy="12" r="10" />
    <line x1="12" y1="16" x2="12" y2="12" />
    <line x1="12" y1="8" x2="12.01" y2="8" />
  `,
}
</script>

<style scoped>
.alert-banner {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-start;
  gap: var(--space-3);
  padding: 12px 16px;
  border-radius: var(--radius-md);
  font-size: var(--fs-sm);
  line-height: 1.5;
}

.alert-banner__icon {
  flex-shrink: 0;
  margin-top: 2px;
  display: flex;
  align-items: center;
  justify-content: center;
}

.alert-banner__content {
  flex: 1;
  min-width: 0;
}

.alert-banner__title {
  margin: 0 0 var(--space-1);
  font-size: var(--fs-base);
  font-weight: 600;
  color: inherit;
  line-height: 1.3;
}

.alert-banner__message {
  margin: 0;
  color: inherit;
  word-wrap: break-word;
}

.alert-banner__actions {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  flex-shrink: 0;
}

.alert-banner__close {
  flex-shrink: 0;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  padding: 0;
  border: none;
  background: transparent;
  color: inherit;
  opacity: 0.6;
  border-radius: var(--radius-sm);
  cursor: pointer;
  transition: opacity var(--transition-fast), background var(--transition-fast);
  margin-left: auto;
}

.alert-banner__close:hover {
  opacity: 1;
  background: rgba(0, 0, 0, 0.06);
}

.alert-banner__close:focus-visible {
  outline: var(--focus-ring);
  outline-offset: var(--focus-ring-offset);
}

.alert-banner--dismissible .alert-banner__content {
  padding-right: var(--space-2);
}

/* Variants */
.alert-banner--error {
  background: var(--color-risk-high-bg);
  border: 1px solid var(--color-risk-high-border);
  color: #991B1B;
}

.alert-banner--warning {
  background: var(--color-risk-med-bg);
  border: 1px solid var(--color-risk-med-border);
  color: var(--color-risk-med-hover);
}

.alert-banner--info {
  background: var(--color-info-bg);
  border: 1px solid var(--color-info-border);
  color: var(--color-info-hover);
}

.alert-banner--success {
  background: var(--color-risk-low-bg);
  border: 1px solid var(--color-risk-low-border);
  color: var(--color-risk-low-hover);
}

/* Reduced motion */
@media (prefers-reduced-motion: reduce) {
  .alert-banner__close {
    transition-duration: 0.01ms !important;
  }
}

/* Print */
@media print {
  .alert-banner {
    -webkit-print-color-adjust: exact;
    print-color-adjust: exact;
  }
}
</style>