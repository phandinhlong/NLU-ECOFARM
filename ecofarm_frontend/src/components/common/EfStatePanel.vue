<script setup lang="ts>
import { computed } from 'vue'

type Variant = 'empty' | 'loading' | 'error' | 'skeleton'
type Size = 'sm' | 'default' | 'lg'

const props = withDefaults(
  defineProps<{
    variant?: Variant
    title?: string
    description?: string
    icon?: string
    actionLabel?: string
    actionVariant?: 'primary' | 'secondary' | 'ghost'
    size?: Size
    skeletonRows?: number
    skeletonHeight?: number
  }>(),
  { variant: 'empty', size: 'default', skeletonRows: 5, skeletonHeight: 48 },
)

const emit = defineEmits<{
  (e: 'action'): void
}>()

const variantClass = computed(() => {
  return `state-panel--${props.variant}`
})

const sizeClass = computed(() => {
  return props.size !== 'default' ? `state-panel--${props.size}` : ''
})

const handleAction = () => {
  emit('action')
}

const skeletonRows = computed(() => Array.from({ length: props.skeletonRows }, (_, i) => i))

const defaultIcon = computed(() => {
  switch (props.variant) {
    case 'loading':
      return 'spinner'
    case 'error':
      return 'alert-circle'
    default:
      return 'inbox'
  }
})

const spinner = {
  template: `
    <svg width="48" height="48" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" style="animation: spin 1s linear infinite;">
      <circle cx="12" cy="12" r="10" stroke-opacity="0.25" />
      <path d="M12 2a10 10 0 0 1 10 10" stroke-opacity="1" stroke-linecap="round" />
    </svg>
    <style>@keyframes spin { to { transform: rotate(360deg); } }</style>
  `,
}

const alertCircle = {
  template: `
    <svg width="48" height="48" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5">
      <circle cx="12" cy="12" r="10" />
      <line x1="12" y1="8" x2="12" y2="12" />
      <line x1="12" y1="16" x2="12.01" y2="16" />
    </svg>
  `,
}

const inbox = {
  template: `
    <svg width="48" height="48" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5">
      <rect x="3" y="3" width="18" height="18" rx="2" />
      <path d="M3 9h18M9 3v18" />
    </svg>
  `,
}
</script>

<template>
  <div
    v-if="variant !== 'skeleton'"
    :class="[
      'state-panel',
      variantClass,
      sizeClass,
    ]"
    role="status"
    :aria-live="variant === 'loading' ? 'polite' : 'off'"
  >
    <div v-if="icon" class="state-icon" aria-hidden="true">
      <svg width="48" height="48" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5">
        <component :is="icon" />
      </svg>
    </div>
    <div v-else class="state-icon" aria-hidden="true">
      <component :is="defaultIcon" />
    </div>

    <h3 v-if="title" class="state-panel__title">{{ title }}</h3>
    <p v-if="description" class="state-panel__description">{{ description }}</p>

    <button
      v-if="actionLabel"
      type="button"
      class="btn"
      :class="[`btn-${actionVariant}`, 'btn-sm']"
      @click="handleAction"
    >
      {{ actionLabel }}
    </button>
  </div>

  <div v-else class="state-panel state-panel--skeleton" :class="sizeClass" role="status" aria-live="polite" aria-label="Đang tải nội dung">
    <div
      v-for="index in skeletonRows"
      :key="index"
      class="skeleton-box"
      :style="{ height: `${skeletonHeight}px` }"
      aria-hidden="true"
    />
  </div>
</template>

<style scoped>
.state-panel {
  background: var(--color-surface-card);
  border: 1px dashed var(--color-border-strong);
  border-radius: var(--radius-lg);
  padding: var(--space-8) var(--space-4);
  text-align: center;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: var(--space-3);
}

.state-panel--sm {
  padding: var(--space-5) var(--space-3);
}

.state-panel--lg {
  padding: var(--space-10) var(--space-6);
}

.state-panel--error {
  border-style: solid;
  border-color: var(--color-risk-high-border);
  background: var(--color-risk-high-bg);
}

.state-panel--loading {
  color: var(--color-text-muted);
}

.state-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 48px;
  height: 48px;
  border-radius: var(--radius-full);
  background: var(--color-surface-muted);
  color: var(--color-text-muted);
}

.state-panel--error .state-icon {
  background: #FEE2E2;
  color: var(--color-risk-high);
}

.state-panel--loading .state-icon {
  background: var(--color-primary-teal-soft);
  color: var(--color-primary-teal);
}

.state-panel__title {
  margin: 0;
  font-size: var(--fs-base);
  font-weight: 600;
  color: var(--color-text-primary);
}

.state-panel--sm .state-panel__title {
  font-size: var(--fs-sm);
}

.state-panel--lg .state-panel__title {
  font-size: var(--fs-md);
}

.state-panel__description {
  margin: 0;
  font-size: var(--fs-sm);
  color: var(--color-text-secondary);
  max-width: 46ch;
}

.state-panel--sm .state-panel__description {
  font-size: var(--fs-xs);
}

.state-panel--lg .state-panel__description {
  font-size: var(--fs-base);
}

/* Skeleton */
.state-panel--skeleton {
  background: var(--color-surface-card);
  border: 1px dashed var(--color-border-strong);
  border-radius: var(--radius-lg);
  padding: var(--space-5);
  display: flex;
  flex-direction: column;
  gap: var(--space-3);
}

.skeleton-box {
  border-radius: var(--radius-md);
  background: linear-gradient(
    90deg,
    var(--color-border) 25%,
    var(--color-surface-muted) 50%,
    var(--color-border) 75%
  );
  background-size: 200% 100%;
  animation: ef-shimmer 1.4s ease-in-out infinite;
}

@keyframes ef-shimmer {
  0% {
    background-position: 100% 0;
  }
  100% {
    background-position: -100% 0;
  }
}

/* Reduced motion */
@media (prefers-reduced-motion: reduce) {
  .skeleton-box {
    animation: none;
    background: var(--color-surface-muted);
  }
  .state-icon svg {
    animation: none !important;
  }
}

/* Print */
@media print {
  .state-panel {
    break-inside: avoid;
  }
}
</style>