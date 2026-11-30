<script setup lang="ts">
import { ref, computed } from 'vue'

interface Column<T = Record<string, unknown>> {
  key: string
  label: string
  width?: string
  minWidth?: string
  align?: 'left' | 'center' | 'right'
  sortable?: boolean
  render?: (row: T, index: number) => unknown
  headerClass?: string
  cellClass?: string | ((row: T) => string)
}

const props = withDefaults(
  defineProps<{
    columns?: Column[]
    data?: Record<string, unknown>[]
    keyField?: string
    striped?: boolean
    hoverable?: boolean
    selectable?: boolean
    selectedKeys?: (string | number)[]
    loading?: boolean
    emptyText?: string
    showHeader?: boolean
    stickyHeader?: boolean
    minWidth?: string
  }>(),
  { columns: () => [], data: () => [], keyField: 'id', striped: false, hoverable: true, selectable: false, selectedKeys: () => [], loading: false, emptyText: 'Không có dữ liệu', showHeader: true, stickyHeader: true, minWidth: '640px' },
)

const emit = defineEmits<{
  (e: 'row-click', row: Record<string, unknown>, index: number): void
  (e: 'row-dblclick', row: Record<string, unknown>, index: number): void
  (e: 'selection-change', keys: (string | number)[]): void
  (e: 'sort-change', column: Column, order: 'asc' | 'desc' | null): void
}>()

const sortColumn = ref<Column | null>(null)
const sortOrder = ref<'asc' | 'desc' | null>(null)

const rowClass = (row: Record<string, unknown>, index: number) => {
  const classes: string[] = []
  const key = row[props.keyField] as string | number
  if (props.selectedKeys.includes(key)) classes.push('is-selected')
  if (props.striped && index % 2 === 1) classes.push('is-striped')
  return classes.join(' ')
}

const handleRowClick = (row: Record<string, unknown>, index: number) => {
  emit('row-click', row, index)
  if (props.selectable) {
    const key = row[props.keyField] as string | number
    const newSelected = props.selectedKeys.includes(key)
      ? props.selectedKeys.filter((k) => k !== key)
      : [...props.selectedKeys, key]
    emit('selection-change', newSelected)
  }
}

const handleRowDblClick = (row: Record<string, unknown>, index: number) => {
  emit('row-dblclick', row, index)
}

const handleSort = (column: Column) => {
  if (!column.sortable) return
  if (sortColumn.value === column) {
    if (sortOrder.value === 'asc') sortOrder.value = 'desc'
    else if (sortOrder.value === 'desc') sortOrder.value = null
    else sortOrder.value = 'asc'
  } else {
    sortColumn.value = column
    sortOrder.value = 'asc'
  }
  emit('sort-change', column, sortOrder.value)
}

const getSortIcon = (column: Column) => {
  if (sortColumn.value !== column || !sortOrder.value) return 'sort'
  return sortOrder.value === 'asc' ? 'sort-up' : 'sort-down'
}

const cellStyle = (column: Column) => {
  const style: Record<string, string> = {}
  if (column.width) style.width = column.width
  if (column.minWidth) style.minWidth = column.minWidth
  if (column.align) style.textAlign = column.align
  return style
}

const headerCellStyle = (column: Column) => {
  const style: Record<string, string> = {}
  if (column.width) style.width = column.width
  if (column.minWidth) style.minWidth = column.minWidth
  if (column.align) style.textAlign = column.align
  return style
}
</script>

<template>
  <div class="ef-table-wrapper">
    <div class="ef-table-container" :style="{ minWidth }">
      <table class="table" role="grid" :aria-busy="loading">
        <thead v-if="showHeader && columns.length">
          <tr role="row">
            <th
              v-for="column in columns"
              :key="column.key"
              :class="['ef-table-th', column.headerClass, { sortable: column.sortable, 'is-sorted': sortColumn === column }]"
              :style="headerCellStyle(column)"
              scope="col"
              role="columnheader"
              :aria-sort="sortColumn === column ? (sortOrder === 'asc' ? 'ascending' : sortOrder === 'desc' ? 'descending' : 'none') : 'none'"
            >
              <button
                v-if="column.sortable"
                type="button"
                class="ef-sort"
                @click="handleSort(column)"
              >
                <span>{{ column.label }}</span>
                <svg class="ef-sort-icon" width="10" height="10" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true">
                  <path v-if="getSortIcon(column) === 'sort'" d="M7 10l5 5 5-5M7 14l5-5 5 5" />
                  <path v-else-if="getSortIcon(column) === 'sort-up'" d="M7 14l5-5 5 5" stroke-width="2.5" />
                  <path v-else d="M7 10l5 5 5-5" stroke-width="2.5" />
                </svg>
              </button>
              <span v-else>{{ column.label }}</span>
            </th>
          </tr>
        </thead>
        <tbody>
          <tr
            v-for="(row, index) in data"
            :key="row[keyField] as string | number"
            :class="rowClass(row, index)"
            role="row"
            @click="handleRowClick(row, index)"
            @dblclick="handleRowDblClick(row, index)"
            tabindex="0"
            @keydown.enter="handleRowClick(row, index)"
            @keydown.space.prevent="handleRowClick(row, index)"
          >
            <td
              v-for="column in columns"
              :key="column.key"
              :class="[
                'ef-table-td',
                column.cellClass ? (typeof column.cellClass === 'function' ? column.cellClass(row) : column.cellClass) : '',
              ]"
              :style="cellStyle(column)"
              role="gridcell"
            >
              <component
                v-if="column.render"
                :is="column.render(row, index)"
              />
              <span v-else>{{ row[column.key] ?? '' }}</span>
            </td>
          </tr>
          <tr v-if="!loading && data.length === 0" class="ef-table-empty-row">
            <td :colspan="columns.length" class="ef-table-empty">
              <div class="ef-empty">
                <div class="ef-empty__icon">
                  <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" aria-hidden="true">
                    <rect x="3" y="3" width="18" height="18" rx="2" />
                    <path d="M3 9h18M9 3v18" />
                  </svg>
                </div>
                <p class="ef-empty__title">{{ emptyText }}</p>
              </div>
            </td>
          </tr>
          <tr v-if="loading" class="ef-table-loading-row">
            <td :colspan="columns.length" class="ef-table-loading">
              <div class="ef-loading">
                <div class="spinner-border text-primary" role="status" aria-hidden="true">
                  <span class="visually-hidden">Đang tải...</span>
                </div>
                <span class="ef-loading__text">Đang tải dữ liệu...</span>
              </div>
            </td>
          </tr>
        </tbody>
      </table>
    </div>
  </div>
</template>

<style scoped>
.ef-table-wrapper {
  width: 100%;
}

.ef-table-container {
  width: 100%;
  overflow-x: auto;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  background: var(--color-surface-card);
}

.table {
  width: 100%;
  border-collapse: collapse;
  text-align: left;
  font-size: var(--fs-xs);
  min-width: 640px;
}

.ef-table-th {
  position: sticky;
  top: 0;
  background: var(--color-surface-muted);
  color: var(--color-text-secondary);
  font-weight: 700;
  text-transform: uppercase;
  letter-spacing: 0.03em;
  padding: 12px 16px;
  border-bottom: 1px solid var(--color-border);
  white-space: nowrap;
  z-index: var(--z-sticky);
  transition: background-color var(--transition-fast);
}

.ef-table-th.sortable {
  cursor: pointer;
  user-select: none;
}

.ef-table-th.sortable:hover {
  background: var(--color-border);
  color: var(--color-text-primary);
}

.ef-table-th.is-sorted {
  color: var(--color-primary-teal-hover);
  background: var(--color-primary-teal-soft);
}

.ef-sort {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 0;
  border: 0;
  background: transparent;
  color: inherit;
  font: inherit;
  letter-spacing: inherit;
  text-transform: inherit;
  cursor: pointer;
}

.ef-sort-icon {
  opacity: 0.55;
  flex-shrink: 0;
}

.is-sorted .ef-sort-icon {
  opacity: 1;
}

.ef-table-td {
  padding: 12px 16px;
  border-bottom: 1px solid var(--color-border);
  vertical-align: middle;
  transition: background-color var(--transition-fast);
}

.table > tbody > tr:last-child > .ef-table-td {
  border-bottom: none;
}

.table > tbody > tr:hover > .ef-table-td {
  background: var(--color-bg-app);
}

.table > tbody > tr.is-selected > .ef-table-td {
  background: var(--color-primary-teal-soft);
}

.table > tbody > tr.is-striped > .ef-table-td {
  background: var(--color-surface-muted);
}

.ef-table-empty-row > td {
  padding: 0;
  border-bottom: none;
}

.ef-table-empty {
  padding: var(--space-10) var(--space-5);
  text-align: center;
}

.ef-table-loading-row > td {
  padding: 0;
  border-bottom: none;
}

.ef-table-loading {
  padding: var(--space-10) var(--space-5);
  text-align: center;
}

.ef-loading {
  display: inline-flex;
  flex-direction: column;
  align-items: center;
  gap: var(--space-2);
  color: var(--color-text-muted);
  font-size: var(--fs-sm);
}

.ef-loading__text {
  font-size: var(--fs-sm);
}

/* Empty state */
.ef-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: var(--space-2);
  padding: var(--space-6) var(--space-5);
  text-align: center;
}

.ef-empty__icon {
  display: grid;
  place-items: center;
  width: 48px;
  height: 48px;
  border-radius: var(--radius-full);
  background: var(--color-surface-muted);
  color: var(--color-text-muted);
  font-size: 1.5rem;
}

.ef-empty__title {
  font-size: var(--fs-base);
  font-weight: 600;
  color: var(--ink-900);
  margin: 0;
}

/* Reduced motion */
@media (prefers-reduced-motion: reduce) {
  .ef-table-th,
  .ef-table-td {
    transition-duration: 0.01ms !important;
  }
}

/* Print */
@media print {
  .ef-table-container {
    overflow: visible;
    border: none;
    border-radius: 0;
  }
  .table {
    min-width: auto;
  }
  .ef-table-th {
    position: static;
  }
}
</style>