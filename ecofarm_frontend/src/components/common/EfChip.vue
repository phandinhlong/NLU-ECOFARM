<script setup lang="ts">
import { computed } from 'vue'

type Variant = 'default' | 'filter' | 'status'

const props = withDefaults(
  defineProps<{
    label: string
    variant?: Variant
    selected?: boolean
    disabled?: boolean
    removable?: boolean
    icon?: string
    count?: number
    size?: 'sm' | 'default'
  }>(),
  { variant: 'default', selected: false, disabled: false, removable: false, size: 'default' },
)

const emit = defineEmits<{
  (e: 'click'): void
  (e: 'remove'): void
}>()

const variantClass = computed(() => {
  switch (props.variant) {
    case 'filter':
      return 'ef-chip--filter'
    case 'status':
      return 'ef-chip--status'
    default:
      return 'ef-chip--default'
  }
})

const sizeClass = computed(() => {
  return props.size === 'sm' ? 'ef-chip--sm' : ''
})

const handleClick = () => {
  if (props.disabled) return
  emit('click')
}

const handleRemove = (event: MouseEvent) => {
  event.stopPropagation()
  if (props.disabled) return
  emit('remove')
}

const handleKeyDown = (event: KeyboardEvent) => {
  if (props.disabled) return
  if (event.key === 'Enter' || event.key === ' ') {
    event.preventDefault()
    emit('click')
  }
}
</script>

<template>
  <button
    v-if="!removable"
    type="button"
    :class="[
      'ef-chip',
      variantClass,
      sizeClass,
      { 'is-selected': selected, 'is-disabled': disabled },
    ]"
    :disabled="disabled"
    :aria-pressed="selected"
    :aria-disabled="disabled"
    @click="handleClick"
    @keydown="handleKeyDown"
  >
    <svg v-if="icon" class="ef-chip__icon" width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true">
      <component :is="icon" />
    </svg>
    <span class="ef-chip__label">{{ label }}</span>
    <span v-if="count !== undefined && count !== null" class="ef-chip__count">{{ count }}</span>
  </button>

  <span v-else class="ef-chip ef-chip--removable" :class="[variantClass, sizeClass, { 'is-selected': selected, 'is-disabled': disabled }]" role="button" tabindex="0" :aria-pressed="selected" :aria-disabled="disabled" @click="handleClick" @keydown="handleKeyDown">
    <svg v-if="icon" class="ef-chip__icon" width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true">
      <component :is="icon" />
    </svg>
    <span class="ef-chip__label">{{ label }}</span>
    <span v-if="count !== undefined && count !== null" class="ef-chip__count">{{ count }}</span>
    <button
      type="button"
      class="ef-chip__remove"
      @click="handleRemove"
      :aria-label="`Xóa ${label}`"
    >
      <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" aria-hidden="true">
        <line x1="18" y1="6" x2="6" y2="18"></line>
        <line x1="6" y1="6" x2="18" y2="18"></line>
      </svg>
    </button>
  </span>
</template>

<style scoped>
.ef-chip {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 4px 10px;
  border-radius: var(--radius-full);
  font-size: var(--fs-xs);
  font-weight: 600;
  line-height: 1.5;
  white-space: nowrap;
  vertical-align: middle;
  cursor: pointer;
  transition: all var(--transition-fast);
  border: 1px solid var(--color-border-strong);
  background: var(--color-surface-card);
  color: var(--color-text-secondary);
}

.ef-chip--sm {
  padding: 2px 8px;
  font-size: var(--fs-xs);
  gap: 4px;
}

.ef-chip__icon {
  flex-shrink: 0;
}

.ef-chip__label {
  line-height: 1;
}

.ef-chip__count {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 18px;
  height: 18px;
  padding: 0 4px;
  border-radius: var(--radius-full);
  font-size: var(--fs-xs);
  font-weight: 700;
  line-height: 1;
  background: var(--color-surface-muted);
  color: var(--color-text-muted);
}

.ef-chip:hover:not(.is-disabled):not(.is-selected) {
  border-color: var(--color-primary-teal);
  color: var(--color-primary-teal);
  background: var(--color-primary-teal-soft);
}

.ef-chip.is-selected {
  background: var(--color-primary-navy);
  border-color: var(--color-primary-navy);
  color: var(--color-text-inverse);
}

.ef-chip.is-selected .ef-chip__count {
  background: rgba(255, 255, 255, 0.2);
  color: var(--color-text-inverse);
}

.ef-chip.is-disabled {
  opacity: 0.5;
  cursor: not-allowed;
}

.ef-chip:focus-visible {
  outline: var(--focus-ring);
  outline-offset: var(--focus-ring-offset);
}

/* Filter variant */
.ef-chip--filter {
  /* Uses default styles */
}

/* Status variant - matches old ef-chip */
.ef-chip--status {
  border: 1px solid var(--plate-rule);
  background: transparent;
  color: inherit;
}

.ef-chip--status::before {
  content: '';
  width: 6px;
  height: 6px;
  border-radius: 0;
  background: currentColor;
  flex: 0 0 auto;
  margin-right: 2px;
}

.ef-chip--status.is-selected::before {
  background: currentColor;
}

/* Removable chip */
.ef-chip--removable {
  padding-right: 6px;
}

.ef-chip__remove {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 20px;
  height: 20px;
  margin-left: 4px;
  padding: 0;
  border: none;
  background: transparent;
  color: inherit;
  opacity: 0.6;
  border-radius: 50%;
  cursor: pointer;
  transition: opacity var(--transition-fast), background var(--transition-fast);
}

.ef-chip__remove:hover {
  opacity: 1;
  background: rgba(0, 0, 0, 0.08);
}

.ef-chip__remove:focus-visible {
  outline: var(--focus-ring);
  outline-offset: var(--focus-ring-offset);
}

.is-selected .ef-chip__remove {
  color: var(--color-text-inverse);
}

.is-selected .ef-chip__remove:hover {
  background: rgba(255, 255, 255, 0.2);
}

/* Reduced motion */
@media (prefers-reduced-motion: reduce) {
  .ef-chip,
  .ef-chip__remove {
    transition-duration: 0.01ms !important;
  }
}

/* Print */
@media print {
  .ef-chip {
    -webkit-print-color-adjust: exact;
    print-color-adjust: exact;
  }
}
</style>