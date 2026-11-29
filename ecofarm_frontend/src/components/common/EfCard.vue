<script setup lang="ts">
import { computed } from 'vue'

type Variant = 'default' | 'kpi'
type Padding = 'sm' | 'default' | 'lg'

const props = withDefaults(
  defineProps<{
    variant?: Variant
    padding?: Padding
    bordered?: boolean
    hoverable?: boolean
    header?: boolean
    title?: string
    subtitle?: string
    actions?: boolean
  }>(),
  { variant: 'default', padding: 'default', bordered: true, hoverable: false, header: false, actions: false },
)

const variantClass = computed(() => {
  switch (props.variant) {
    case 'kpi':
      return 'kpi-card'
    default:
      return 'card'
  }
})

const paddingClass = computed(() => {
  switch (props.padding) {
    case 'sm':
      return 'card-padding-sm'
    case 'lg':
      return 'card-padding-lg'
    default:
      return ''
  }
})
</script>

<template>
  <div
    :class="[
      variantClass,
      paddingClass,
      { 'card-bordered': bordered, 'card-hoverable': hoverable, 'has-header': header },
    ]"
  >
    <header v-if="header || $slots.header" class="card-header">
      <div class="card-header__main">
        <h3 v-if="title" class="card-title">{{ title }}</h3>
        <p v-if="subtitle" class="card-subtitle">{{ subtitle }}</p>
        <slot name="header" />
      </div>
      <div v-if="actions || $slots.actions" class="card-header__actions">
        <slot name="actions" />
      </div>
    </header>

    <div class="card-body">
      <slot />
    </div>

    <footer v-if="$slots.footer" class="card-footer">
      <slot name="footer" />
    </footer>
  </div>
</template>

<style scoped>
.card {
  background: var(--color-surface-card);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-sm);
  padding: var(--space-4);
  min-width: 0;
}

@media (min-width: 768px) {
  .card {
    padding: var(--space-5);
  }
}

.card-bordered:not(.card) {
  border: 1px solid var(--color-border);
}

.card-hoverable {
  transition: box-shadow var(--transition-fast), border-color var(--transition-fast);
}

.card-hoverable:hover {
  box-shadow: var(--shadow-md);
  border-color: var(--color-border-strong);
}

.card-header {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-2);
  margin-bottom: var(--space-4);
  padding-bottom: var(--space-3);
  border-bottom: 1px solid var(--color-border);
}

.card-title {
  font-size: var(--fs-md);
  font-weight: 600;
  color: var(--color-text-primary);
  margin: 0;
}

.card-subtitle {
  font-size: var(--fs-xs);
  color: var(--color-text-muted);
  margin-top: 2px;
}

.card-header__actions {
  display: flex;
  align-items: center;
  gap: var(--space-2);
}

.card-body {
  min-width: 0;
}

.card-footer {
  margin-top: var(--space-4);
  padding-top: var(--space-3);
  border-top: 1px solid var(--color-border);
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: flex-end;
  gap: var(--space-2);
}

/* KPI Card variant */
.kpi-card {
  background: var(--color-surface-card);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  padding: var(--space-4);
  box-shadow: var(--shadow-sm);
  display: flex;
  flex-direction: column;
  gap: var(--space-1);
}

.kpi-card .kpi-label {
  font-size: var(--fs-xs);
  font-weight: 600;
  color: var(--color-text-muted);
  text-transform: uppercase;
  letter-spacing: 0.04em;
}

.kpi-card .kpi-value {
  font-size: var(--fs-2xl);
  font-weight: 800;
  color: var(--color-text-primary);
  line-height: 1.2;
}

.kpi-card .kpi-meta {
  font-size: var(--fs-xs);
  color: var(--color-text-secondary);
}

/* Padding variants */
.card-padding-sm {
  padding: var(--space-3) !important;
}

@media (min-width: 768px) {
  .card-padding-sm {
    padding: var(--space-4) !important;
  }
}

.card-padding-lg {
  padding: var(--space-5) !important;
}

@media (min-width: 768px) {
  .card-padding-lg {
    padding: var(--space-6) !important;
  }
}

/* Print */
@media print {
  .card,
  .kpi-card {
    break-inside: avoid;
    box-shadow: none;
  }
}
</style>