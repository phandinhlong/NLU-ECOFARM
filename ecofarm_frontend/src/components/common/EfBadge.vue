<script setup lang="ts">
import { computed } from 'vue'

type Variant = 'high' | 'med' | 'low' | 'info' | 'teal' | 'purple' | 'neutral'

const props = withDefaults(
  defineProps<{
    label: string
    variant?: Variant
    dot?: boolean
    icon?: string
    size?: 'sm' | 'default'
  }>(),
  { variant: 'neutral', dot: false, size: 'default' },
)

const variantClass = computed(() => {
  switch (props.variant) {
    case 'high':
      return 'badge-high'
    case 'med':
      return 'badge-med'
    case 'low':
      return 'badge-low'
    case 'info':
      return 'badge-info'
    case 'teal':
      return 'badge-teal'
    case 'purple':
      return 'badge-purple'
    case 'neutral':
    default:
      return 'badge-neutral'
  }
})

const sizeClass = computed(() => {
  return props.size === 'sm' ? 'badge-sm' : ''
})

const dotStyle = computed(() => {
  const colors: Record<string, string> = {
    high: 'var(--color-risk-high)',
    med: 'var(--color-risk-med)',
    low: 'var(--color-risk-low-hover)',
    info: 'var(--color-info)',
    teal: 'var(--color-primary-teal)',
    purple: '#8B5CF6',
    neutral: 'var(--color-text-muted)',
  }
  return { backgroundColor: colors[props.variant] }
})
</script>

<template>
  <span
    :class="[
      'badge',
      variantClass,
      sizeClass,
      { 'badge--dot': dot },
    ]"
    role="status"
    :aria-label="label"
  >
    <span v-if="dot" class="badge__dot" :style="dotStyle" aria-hidden="true" />
    <svg v-else-if="icon" class="badge__icon" width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true">
      <component :is="icon" />
    </svg>
    <span class="badge__label">{{ label }}</span>
  </span>
</template>

<style scoped>
.badge {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 4px 10px;
  border-radius: var(--radius-full);
  font-size: var(--fs-xs);
  font-weight: 700;
  line-height: 1.3;
  white-space: nowrap;
  vertical-align: middle;
}

.badge-sm {
  padding: 4px 8px;
  font-size: var(--fs-xs);
  gap: 4px;
}

.badge__dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  flex-shrink: 0;
}

.badge__icon {
  flex-shrink: 0;
}

.badge__label {
  line-height: 1;
}

/* Variants */
.badge-high {
  background: var(--color-risk-high-bg);
  color: var(--color-risk-high-hover);
  border: 1px solid var(--color-risk-high-border);
}

.badge-med {
  background: var(--color-risk-med-bg);
  color: var(--color-risk-med-hover);
  border: 1px solid var(--color-risk-med-border);
}

.badge-low {
  background: var(--color-risk-low-bg);
  color: var(--color-risk-low-hover);
  border: 1px solid var(--color-risk-low-border);
}

.badge-info {
  background: var(--color-info-bg);
  color: var(--color-info-hover);
  border: 1px solid var(--color-info-border);
}

.badge-teal {
  background: var(--color-primary-teal-soft);
  color: var(--color-primary-teal-hover);
  border: 1px solid #B2EBF2;
}

.badge-purple {
  background: #F3F0FF;
  color: #7C3AED;
  border: 1px solid #D6BCFA;
}

.badge-neutral {
  background: var(--color-surface-muted);
  color: var(--color-text-muted);
  border: 1px solid var(--color-border);
}

/* Print */
@media print {
  .badge {
    -webkit-print-color-adjust: exact;
    print-color-adjust: exact;
  }
}
</style>