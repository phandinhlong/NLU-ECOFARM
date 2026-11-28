<script setup lang="ts">
import { computed } from 'vue'

const props = withDefaults(
  defineProps<{
    page: number
    size: number
    total: number
    unit?: string
    sizes?: number[]
    /** Server còn trang chưa tải (API dùng con trỏ) */
    hasMore?: boolean
    loading?: boolean
  }>(),
  { unit: 'bản ghi', sizes: () => [10, 20, 50], hasMore: false, loading: false },
)

const emit = defineEmits<{
  (event: 'update:page', value: number): void
  (event: 'update:size', value: number): void
  (event: 'load-more'): void
}>()

const pageCount = computed(() => Math.max(1, Math.ceil(props.total / props.size)))
const start = computed(() => (props.total === 0 ? 0 : props.page * props.size + 1))
const end = computed(() => Math.min((props.page + 1) * props.size, props.total))

/** Cửa sổ số trang quanh trang hiện tại, tối đa 5 nút. */
const pageNumbers = computed<number[]>(() => {
  const total = pageCount.value
  if (total <= 7) return Array.from({ length: total }, (_, index) => index)
  const from = Math.max(0, Math.min(props.page - 2, total - 5))
  return Array.from({ length: 5 }, (_, index) => from + index)
})

const goTo = (value: number) => {
  if (props.loading) return
  emit('update:page', Math.min(Math.max(value, 0), pageCount.value - 1))
}

/** Còn dữ liệu chưa tải thì nút "sau" tải tiếp thay vì bị vô hiệu. */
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
</script>

<template>
  <footer class="ef-panel__foot ef-pager">
    <p class="ef-pager__summary">
      Hiển thị <strong>{{ start }}–{{ end }}</strong> trên
      <strong>{{ total }}{{ hasMore ? '+' : '' }}</strong> {{ unit }}
      <span v-if="hasMore" class="ef-pager__hint">· còn dữ liệu chưa tải</span>
    </p>

    <div class="ef-pager__controls">
      <BButton
        v-if="hasMore"
        size="sm"
        variant="outline-secondary"
        :disabled="loading"
        @click="emit('load-more')"
      >
        <FontAwesomeIcon icon="plus" aria-hidden="true" /> Tải thêm
      </BButton>

      <label class="ef-pager__size">
        <span class="visually-hidden">Số dòng mỗi trang</span>
        <BFormSelect
          class="form-select-sm"
          :model-value="size"
          aria-label="Số dòng mỗi trang"
          @change="changeSize"
        >
          <option v-for="option in sizes" :key="option" :value="option">{{ option }} / trang</option>
        </BFormSelect>
      </label>

      <nav aria-label="Phân trang">
        <ul class="pagination pagination-sm mb-0">
          <li class="page-item" :class="{ disabled: page === 0 || loading }">
            <button
              class="page-link"
              type="button"
              aria-label="Trang trước"
              :disabled="page === 0 || loading"
              @click="goTo(page - 1)"
            >
              <FontAwesomeIcon icon="chevron-left" aria-hidden="true" />
            </button>
          </li>
          <li
            v-for="item in pageNumbers"
            :key="item"
            class="page-item"
            :class="{ active: item === page }"
          >
            <button
              class="page-link"
              type="button"
              :aria-current="item === page ? 'page' : undefined"
              :aria-label="`Trang ${item + 1}`"
              @click="goTo(item)"
            >
              {{ item + 1 }}
            </button>
          </li>
          <li class="page-item" :class="{ disabled: !canNext || loading }">
            <button
              class="page-link"
              type="button"
              aria-label="Trang sau"
              :disabled="!canNext || loading"
              @click="goNext"
            >
              <FontAwesomeIcon icon="chevron-right" aria-hidden="true" />
            </button>
          </li>
        </ul>
      </nav>
    </div>
  </footer>
</template>
