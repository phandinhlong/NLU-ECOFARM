import { computed, ref, watch } from 'vue'

export type SortDir = 'asc' | 'desc' | null

/**
 * Sắp xếp ba trạng thái cho bảng quản lý: tăng → giảm → mặc định.
 * Dữ liệu vào đã là "trang hiện tại" nên chỉ sắp xếp trong bộ đang hiển thị.
 */
export function useSortable<T extends object>(rows: () => T[]) {
  const sortKey = ref<string | null>(null)
  const sortDir = ref<SortDir>(null)

  const toggle = (key: string) => {
    if (sortKey.value !== key) {
      sortKey.value = key
      sortDir.value = 'asc'
      return
    }
    if (sortDir.value === 'asc') {
      sortDir.value = 'desc'
      return
    }
    sortKey.value = null
    sortDir.value = null
  }

  const compare = (a: unknown, b: unknown): number => {
    if (a == null && b == null) return 0
    if (a == null) return 1
    if (b == null) return -1
    if (typeof a === 'number' && typeof b === 'number') return a - b
    if (typeof a === 'boolean' && typeof b === 'boolean') return Number(a) - Number(b)
    return String(a).localeCompare(String(b), 'vi', { numeric: true, sensitivity: 'base' })
  }

  const sorted = computed<T[]>(() => {
    const key = sortKey.value
    const dir = sortDir.value
    if (!key || !dir) return rows()
    const list = [...rows()].sort((left, right) =>
      compare((left as Record<string, unknown>)[key], (right as Record<string, unknown>)[key]),
    )
    return dir === 'asc' ? list : list.reverse()
  })

  return { sortKey, sortDir, toggle, sorted }
}
