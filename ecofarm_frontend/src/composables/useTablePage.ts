import { computed, ref, watch } from 'vue'

export interface TablePageOptions {
  /** Các lựa chọn số dòng mỗi trang */
  sizes?: number[]
  /** Số dòng mặc định */
  initialSize?: number
}

/**
 * Phân trang phía client cho danh sách quản lý.
 * API hiện tại trả theo con trỏ (hasMore) nên tổng ở đây là tổng của
 * những bản ghi đã tải; nếu server còn dữ liệu, PagerBar hiển thị thêm
 * nút "Tải thêm".
 */
export function useTablePage<T>(rows: () => T[], options: TablePageOptions = {}) {
  const sizes = options.sizes ?? [10, 20, 50]
  const size = ref(options.initialSize ?? 20)
  const page = ref(0)

  const total = computed(() => rows().length)
  const pageCount = computed(() => Math.max(1, Math.ceil(total.value / size.value)))
  const start = computed(() => (total.value === 0 ? 0 : page.value * size.value + 1))
  const end = computed(() => Math.min((page.value + 1) * size.value, total.value))

  const paged = computed<T[]>(() => {
    const from = page.value * size.value
    return rows().slice(from, from + size.value)
  })

  const goTo = (value: number) => {
    const target = Math.min(Math.max(value, 0), pageCount.value - 1)
    if (target !== page.value) page.value = target
  }

  const next = () => goTo(page.value + 1)
  const prev = () => goTo(page.value - 1)
  const reset = () => {
    page.value = 0
  }

  watch([size, total], () => {
    if (page.value > pageCount.value - 1) page.value = pageCount.value - 1
  })

  return {
    page,
    size,
    sizes,
    total,
    pageCount,
    start,
    end,
    rows: paged,
    goTo,
    next,
    prev,
    reset,
  }
}
