<script setup lang="ts">
import { computed } from 'vue'
import { STATUS_META, type BatchStatus } from '@/api/types/batch'

/**
 * Stage rail — the batch lifecycle as one segmented track.
 * It is the same object in the list, the detail header and the activation
 * stepper, so "where is this batch" is answered the same way everywhere.
 */
const props = withDefaults(
  defineProps<{
    status: BatchStatus | string
    labels?: boolean
    size?: 'sm' | 'lg'
  }>(),
  { labels: false, size: 'sm' },
)

const STAGES: { key: BatchStatus; label: string }[] = [
  { key: 'DRAFT', label: 'Nháp' },
  { key: 'GROWING', label: 'Canh tác' },
  { key: 'HARVESTED', label: 'Thu hoạch' },
  { key: 'QC_PASSED', label: 'Kiểm định' },
  { key: 'ANCHORING', label: 'Neo chuỗi' },
  { key: 'ACTIVE', label: 'Kích hoạt' },
]

const INDEX: Record<string, number> = {
  DRAFT: 0,
  GROWING: 1,
  HARVESTED: 2,
  QC_PASSED: 3,
  ANCHORING: 4,
  ACTIVE: 5,
  SHIPPED: 5,
  REJECTED: 3,
  ANCHOR_FAILED: 4,
  RECALLED: 5,
}

const FAILED = new Set(['REJECTED', 'ANCHOR_FAILED', 'RECALLED'])

const current = computed(() => INDEX[String(props.status)] ?? 0)
const failed = computed(() => FAILED.has(String(props.status)))
const pending = computed(() => String(props.status) === 'ANCHORING')

const label = computed(() => {
  const meta = STATUS_META[props.status as BatchStatus]
  return meta?.label ?? String(props.status)
})

const stateOf = (index: number): 'done' | 'current' | 'todo' => {
  if (index < current.value) return 'done'
  if (index === current.value) return 'current'
  return 'todo'
}

const cellClass = (index: number) => {
  const state = stateOf(index)
  if (state === 'done') return 'ef-rail__seg--done'
  if (state === 'current') {
    if (failed.value) return 'ef-rail__seg--fail'
    if (pending.value) return 'ef-rail__seg--warn'
    return 'ef-rail__seg--current'
  }
  return ''
}

const ariaLabel = computed(
  () => `Trạng thái lô: ${label.value}, bước ${current.value + 1} trên ${STAGES.length}`,
)
</script>

<template>
  <div class="ef-rail-wrap" :class="{ 'ef-rail-wrap--labels': labels }">
    <div
      class="ef-rail"
      :class="{ 'ef-rail--lg': size === 'lg' }"
      role="img"
      :aria-label="ariaLabel"
    >
      <span
        v-for="(stage, index) in STAGES"
        :key="stage.key"
        class="ef-rail__seg"
        :class="cellClass(index)"
        :data-stage="stage.key"
      />
    </div>
    <div v-if="labels" class="ef-rail-labels" aria-hidden="true">
      <span
        v-for="(stage, index) in STAGES"
        :key="stage.key"
        :data-state="stateOf(index)"
      >
        {{ stage.label }}
      </span>
    </div>
  </div>
</template>

<style scoped>
.ef-rail-wrap--labels {
  width: 100%;
}

/* Ensure labels are 12px as per DESIGN.md §5.14 */
.ef-rail-labels {
  display: flex;
  justify-content: space-between;
  gap: var(--space-2);
  font-size: var(--fs-xs); /* 12px */
  color: var(--ink-400);
  letter-spacing: 0.01em;
}

/* Accent bar on active label */
.ef-rail-labels span[data-state='current'] {
  color: var(--brand-700);
  font-weight: 600;
  position: relative;
}

.ef-rail-labels span[data-state='current']::after {
  content: '';
  position: absolute;
  bottom: -4px;
  left: 50%;
  transform: translateX(-50%);
  width: 100%;
  max-width: 48px;
  height: 2px;
  background: var(--color-primary-teal);
  border-radius: 1px;
}
</style>