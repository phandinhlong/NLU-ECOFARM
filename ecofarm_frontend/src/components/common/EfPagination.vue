<script setup lang="ts">
import { computed } from 'vue'

const props = withDefaults(
  defineProps<{
    page: number
    size: number
    total: number
    unit?: string
    sizes?: number[]
    hasMore?: boolean
    loading?: boolean
    showSizeSelector?: boolean
    showQuickJumper?: boolean
  }>(),
  { unit: 'bản ghi', sizes: () => [10, 20, 50], hasMore: false, loading: false, showSizeSelector: true, showQuickJumper: false },
)

const emit = defineEmits<{
  (e: 'update:page', value: number): void
  (e: 'update:size', value: number): void
  (e: 'load-more'): void
}>()

const pageCount = computed(() => Math.max(1, Math.ceil(props.total / props.size)))
const start = computed(() => (props.total === 0 ? 0 : props.page * props.size + 1))
const end = computed(() => Math.min((props.page + 1) * props.size, props.total))

const pageNumbers = computed<number[]>(() => {
  const total = pageCount.value
  if (total <= 7) return Array.from({ length: total }, (_, index) => index)
  const from = Math.max(0, Math.min(props.page - 2, total - 5))
  return Array.from({ length: 5 }, (_, index) => from + index)
})

const firstPageNumber = computed(() => pageNumbers.value[0] ?? 0)
const lastPageNumber = computed(() => pageNumbers.value[pageNumbers.value.length - 1] ?? 0)

const goTo = (value: number) => {
  if (props.loading) return
  emit('update:page', Math.min(Math.max(value, 0), pageCount.value - 1))
}

const canNext = computed(() => props.page + 1 < pageCount.value || props.hasMore)
const goNext = () => {
  if (props.loading) return
  if (props.page + 1 < pageCount.value) goTo(props.page + 1)
  else if (props.hasMore) emit('load-more')
}

const changeSize = (event: Event) => {
  const value = Number((event.target as HTMLSelectElement).value)
  if (!Number.isFinite(value)) return
  emit('update:size', value)
  emit('update:page', 0)
}

const handleJumper = (event: Event) => {
  const input = event.target as HTMLInputElement
  const value = Number(input.value)
  if (Number.isFinite(value) && value > 0 && value <= pageCount.value) {
    goTo(value - 1)
  }
  input.value = ''
}
</script>

<template>
  <nav class="ef-pagination" :class="{ 'ef-pagination--compact': !showSizeSelector }" aria-label="Phân trang">
    <div class="ef-pagination__summary">
      <span v-if="total === 0">Không có {{ unit }}</span>
      <span v-else>
        Hiển thị <strong>{{ start }}–{{ end }}</strong> trên <strong>{{ total }}{{ hasMore ? '+' : '' }}</strong> {{ unit }}
        <span v-if="hasMore" class="ef-pager__hint">· còn dữ liệu chưa tải</span>
      </span>
    </div>

    <div class="ef-pagination__controls">
      <button
        v-if="hasMore"
        type="button"
        class="btn btn-outline-secondary btn-sm"
        :disabled="loading"
        @click="emit('load-more')"
      >
        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true">
          <line x1="12" y1="5" x2="12" y2="19"></line>
          <polyline points="19 12 12 19 5 12"></polyline>
        </svg>
        Tải thêm
      </button>

      <label v-if="showSizeSelector" class="ef-pagination__size">
        <span class="visually-hidden">Số dòng mỗi trang</span>
        <select
          class="form-select form-select-sm"
          :value="size"
          aria-label="Số dòng mỗi trang"
          @change="changeSize"
          :disabled="loading"
        >
          <option v-for="option in sizes" :key="option" :value="option">{{ option }} / trang</option>
        </select>
      </label>

      <div class="ef-pagination__pages" role="navigation" aria-label="Trang">
        <button
          type="button"
          class="ef-page-btn"
          :class="{ disabled: page === 0 || loading }"
          :disabled="page === 0 || loading"
          :aria-label="`Trang đầu`"
          @click="goTo(0)"
        >
          <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true">
            <polyline points="15 18 9 12 15 6"></polyline>
            <polyline points="15 18 9 12 15 6"></polyline>
          </svg>
        </button>

        <button
          type="button"
          class="ef-page-btn"
          :class="{ disabled: page === 0 || loading }"
          :disabled="page === 0 || loading"
          :aria-label="`Trang trước`"
          @click="goTo(page - 1)"
        >
          <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true">
            <polyline points="15 18 9 12 15 6"></polyline>
          </svg>
        </button>

        <template v-for="item in pageNumbers" :key="item">
          <button
            v-if="item === 0 && firstPageNumber > 0"
            type="button"
            class="ef-page-btn ef-page-btn--ellipsis"
            disabled
            aria-hidden="true"
          >
            …
          </button>

          <button
            v-else
            type="button"
            class="ef-page-btn"
            :class="{ active: item === page }"
            :aria-current="item === page ? 'page' : undefined"
            :aria-label="`Trang ${item + 1}`"
            @click="goTo(item)"
            :disabled="loading"
          >
            {{ item + 1 }}
          </button>

          <button
            v-if="item === pageNumbers.length - 1 && lastPageNumber < pageCount - 1"
            type="button"
            class="ef-page-btn ef-page-btn--ellipsis"
            disabled
            aria-hidden="true"
          >
            …
          </button>
        </template>

        <button
          type="button"
          class="ef-page-btn"
          :class="{ disabled: !canNext || loading }"
          :disabled="!canNext || loading"
          :aria-label="`Trang sau`"
          @click="goNext"
        >
          <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true">
            <polyline points="9 18 15 12 9 6"></polyline>
          </svg>
        </button>

        <button
          type="button"
          class="ef-page-btn"
          :class="{ disabled: page === pageCount - 1 || loading }"
          :disabled="page === pageCount - 1 || loading"
          :aria-label="`Trang cuối`"
          @click="goTo(pageCount - 1)"
        >
          <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true">
            <polyline points="9 18 15 12 9 6"></polyline>
            <polyline points="9 18 15 12 9 6"></polyline>
          </svg>
        </button>
      </div>

      <div v-if="showQuickJumper && pageCount > 1" class="ef-pagination__jumper">
        <span>Đến trang</span>
        <input
          type="number"
          class="ef-pagination__jumper-input"
          min="1"
          :max="pageCount"
          placeholder="{{ pageCount }}"
          @keydown.enter="handleJumper"
          @blur="handleJumper"
          aria-label="Nhập số trang"
          :disabled="loading"
        />
      </div>
    </div>
  </nav>
</template>

<style scoped>
.ef-pagination {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-3) var(--space-4);
  padding: var(--space-3) var(--space-4);
  background: var(--color-surface-card);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  font-size: var(--fs-xs);
}

.ef-pagination--compact {
  padding: var(--space-2) var(--space-3);
}

.ef-pagination__summary {
  margin: 0;
  color: var(--color-text-muted);
  font-size: var(--fs-sm);
  white-space: nowrap;
}

.ef-pagination__summary strong {
  color: var(--color-text-primary);
  font-weight: 600;
}

.ef-pager__hint {
  color: var(--color-text-muted);
  font-weight: 400;
}

.ef-pagination__controls {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--space-3);
}

.ef-pagination__size .form-select {
  width: auto;
  min-width: 104px;
  padding-right: 32px;
}

.ef-pagination__pages {
  display: flex;
  align-items: center;
  gap: 2px;
}

.ef-page-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 30px;
  height: 30px;
  padding: 0 8px;
  border-radius: var(--radius-sm);
  border: 1px solid var(--color-border);
  background: var(--color-surface-card);
  font-weight: 600;
  font-size: var(--fs-xs);
  color: var(--color-text-secondary);
  cursor: pointer;
  transition: all var(--transition-fast);
}

.ef-page-btn:hover:not(.disabled):not(.active) {
  border-color: var(--color-primary-teal);
  color: var(--color-primary-teal);
  background: var(--color-primary-teal-soft);
}

.ef-page-btn.active {
  background: var(--color-primary-navy);
  border-color: var(--color-primary-navy);
  color: var(--color-text-inverse);
}

.ef-page-btn.disabled {
  opacity: 0.5;
  cursor: not-allowed;
}

.ef-page-btn:focus-visible {
  outline: var(--focus-ring);
  outline-offset: var(--focus-ring-offset);
}

.ef-page-btn--ellipsis {
  color: var(--color-text-muted);
  cursor: default;
}

.ef-page-btn--ellipsis:hover {
  background: transparent;
  border-color: var(--color-border);
  color: var(--color-text-muted);
}

.ef-pagination__jumper {
  display: flex;
  align-items: center;
  gap: var(--space-1);
  font-size: var(--fs-xs);
  color: var(--color-text-muted);
}

.ef-pagination__jumper-input {
  width: 50px;
  height: 30px;
  padding: 0 6px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
  font-size: var(--fs-xs);
  font-weight: 600;
  text-align: center;
  color: var(--color-text-primary);
  background: var(--color-surface-card);
}

.ef-pagination__jumper-input:focus {
  outline: none;
  border-color: var(--color-primary-teal);
  box-shadow: 0 0 0 3px rgba(0, 144, 158, 0.15);
}

/* Mobile */
@media (max-width: 576px) {
  .ef-pagination {
    justify-content: center;
    text-align: center;
  }
  .ef-pagination__summary {
    order: -1;
    width: 100%;
    margin-bottom: var(--space-2);
  }
  .ef-pagination__controls {
    justify-content: center;
    width: 100%;
  }
  .ef-pagination__jumper {
    display: none;
  }
}

/* Reduced motion */
@media (prefers-reduced-motion: reduce) {
  .ef-page-btn {
    transition-duration: 0.01ms !important;
  }
}

/* Print */
@media print {
  .ef-pagination {
    display: none !important;
  }
}
</style>