<script setup lang="ts">
/**
 * Ô chọn có tìm kiếm cho danh sách dài (nhà màng 1.226 dòng, giống dưa 1.225 dòng).
 *
 * Vì sao không dùng <select>: trình duyệt vẽ danh sách gốc, không tìm được, và
 * trên điện thoại danh sách hơn 1.000 dòng gần như không dùng được. Ở đây gõ vài
 * ký tự là lọc ra ngay, mỗi dòng hiện mã + tên phụ.
 */
import { computed, nextTick, onBeforeUnmount, ref, watch } from 'vue'
import { FontAwesomeIcon } from '@fortawesome/vue-fontawesome'

interface Option {
  value: number | string
  label: string
  meta?: string
}

const props = withDefaults(
  defineProps<{
    modelValue: number | string | null
    options: Option[]
    label: string
    placeholder?: string
    loading?: boolean
    /** Số dòng tối đa vẽ ra một lúc — danh sách 1.000+ chỉ vẽ phần nhìn thấy. */
    maxRows?: number
  }>(),
  { placeholder: 'Chọn', loading: false, maxRows: 60 },
)

const emit = defineEmits<{ (e: 'update:modelValue', value: number | string | null): void }>()

const open = ref(false)
const keyword = ref('')
const activeIndex = ref(0)
const root = ref<HTMLElement | null>(null)
const searchRef = ref<HTMLInputElement | null>(null)

const selected = computed(() => props.options.find((o) => o.value === props.modelValue) ?? null)

/** Bỏ dấu tiếng Việt để "nha mang" tìm ra "Nhà màng". */
const normalize = (value: string) =>
  value
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .replace(/đ/g, 'd')
    .replace(/Đ/g, 'D')
    .toLowerCase()
    .trim()

const filtered = computed(() => {
  const q = normalize(keyword.value)
  if (!q) return props.options
  return props.options.filter((o) => normalize(`${o.label} ${o.meta ?? ''}`).includes(q))
})

const visible = computed(() => filtered.value.slice(0, props.maxRows))
const hiddenCount = computed(() => Math.max(0, filtered.value.length - visible.value.length))

const openPanel = async () => {
  open.value = true
  keyword.value = ''
  activeIndex.value = Math.max(
    0,
    visible.value.findIndex((o) => o.value === props.modelValue),
  )
  await nextTick()
  searchRef.value?.focus()
}

const close = () => {
  open.value = false
  keyword.value = ''
}

const toggle = () => (open.value ? close() : openPanel())

const choose = (option: Option) => {
  emit('update:modelValue', option.value)
  close()
}

const move = (delta: number) => {
  if (!visible.value.length) return
  activeIndex.value = (activeIndex.value + delta + visible.value.length) % visible.value.length
  nextTick(() => {
    document.getElementById(`ef-ss-opt-${activeIndex.value}`)?.scrollIntoView({ block: 'nearest' })
  })
}

const onKeydown = (event: KeyboardEvent) => {
  if (event.key === 'ArrowDown') {
    event.preventDefault()
    move(1)
  } else if (event.key === 'ArrowUp') {
    event.preventDefault()
    move(-1)
  } else if (event.key === 'Enter') {
    event.preventDefault()
    const option = visible.value[activeIndex.value]
    if (option) choose(option)
  } else if (event.key === 'Escape') {
    close()
  }
}

watch(keyword, () => {
  activeIndex.value = 0
})

const onDocClick = (event: MouseEvent) => {
  if (root.value && !root.value.contains(event.target as Node)) close()
}

watch(open, (isOpen) => {
  if (isOpen) document.addEventListener('mousedown', onDocClick)
  else document.removeEventListener('mousedown', onDocClick)
})

onBeforeUnmount(() => document.removeEventListener('mousedown', onDocClick))
</script>

<template>
  <div ref="root" class="ef-ss">
    <button
      type="button"
      class="ef-ss__trigger"
      :aria-expanded="open"
      :aria-label="label"
      @click="toggle"
    >
      <span class="ef-ss__value">
        <span v-if="selected" class="ef-ss__label">{{ selected.label }}</span>
        <span v-else class="ef-ss__placeholder">
          {{ loading ? 'Đang tải danh sách…' : placeholder }}
        </span>
        <span v-if="selected?.meta" class="ef-ss__meta">{{ selected.meta }}</span>
      </span>
      <FontAwesomeIcon
        :icon="open ? 'chevron-up' : 'chevron-down'"
        class="ef-ss__caret"
        aria-hidden="true"
      />
    </button>

    <div v-if="open" class="ef-ss__pop">
      <div class="ef-ss__search">
        <FontAwesomeIcon icon="magnifying-glass" aria-hidden="true" />
        <input
          ref="searchRef"
          v-model="keyword"
          type="search"
          class="ef-ss__input"
          :placeholder="`Tìm ${label.toLowerCase()}…`"
          :aria-label="`Tìm ${label.toLowerCase()}`"
          @keydown="onKeydown"
        />
        <span class="ef-ss__count">{{ filtered.length }}</span>
      </div>

      <ul v-if="visible.length" class="ef-ss__list" role="listbox" :aria-label="label">
        <li
          v-for="(option, index) in visible"
          :id="`ef-ss-opt-${index}`"
          :key="option.value"
          role="option"
          :aria-selected="option.value === modelValue"
          class="ef-ss__opt"
          :class="{ 'is-active': index === activeIndex, 'is-selected': option.value === modelValue }"
          @click="choose(option)"
          @mouseenter="activeIndex = index"
        >
          <span class="ef-ss__opt-main">
            <span class="ef-ss__opt-label">{{ option.label }}</span>
            <span v-if="option.meta" class="ef-ss__opt-meta">{{ option.meta }}</span>
          </span>
          <FontAwesomeIcon
            v-if="option.value === modelValue"
            icon="check"
            class="ef-ss__check"
            aria-hidden="true"
          />
        </li>
      </ul>

      <p v-else class="ef-ss__empty">Không tìm thấy — thử từ khoá khác.</p>

      <p v-if="hiddenCount" class="ef-ss__more">
        Còn {{ hiddenCount }} dòng nữa — gõ thêm để lọc.
      </p>
    </div>
  </div>
</template>

<style scoped>
.ef-ss {
  position: relative;
}

.ef-ss__trigger {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  width: 100%;
  min-height: 44px;
  padding: 6px 12px;
  border: 1px solid var(--line-strong);
  border-radius: var(--radius-md);
  background: var(--surface);
  text-align: left;
}

.ef-ss__trigger[aria-expanded='true'] {
  border-color: var(--brand-600);
  box-shadow: 0 0 0 3px color-mix(in srgb, var(--brand-600) 18%, transparent);
}

.ef-ss__value {
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.ef-ss__label {
  font-size: var(--fs-sm);
  font-weight: 600;
  color: var(--ink-900);
  overflow-wrap: anywhere;
}

.ef-ss__meta {
  font-size: var(--fs-xs);
  color: var(--ink-500);
  overflow-wrap: anywhere;
}

.ef-ss__placeholder {
  font-size: var(--fs-sm);
  color: var(--ink-500);
}

.ef-ss__caret {
  flex-shrink: 0;
  font-size: 0.7rem;
  color: var(--ink-500);
}

.ef-ss__pop {
  position: absolute;
  z-index: 30;
  top: calc(100% + 6px);
  left: 0;
  right: 0;
  max-height: 320px;
  display: flex;
  flex-direction: column;
  border: 1px solid var(--line-strong);
  border-radius: var(--radius-md);
  background: var(--surface);
  box-shadow: var(--shadow-lg);
  overflow: hidden;
}

.ef-ss__search {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 10px;
  border-bottom: 1px solid var(--line);
  color: var(--ink-500);
}

.ef-ss__input {
  flex: 1 1 auto;
  min-width: 0;
  border: 0;
  outline: none;
  background: transparent;
  color: var(--ink-900);
  font-size: var(--fs-sm);
}

.ef-ss__count {
  font-size: var(--fs-xs);
  color: var(--ink-500);
}

.ef-ss__list {
  margin: 0;
  padding: 4px;
  list-style: none;
  overflow-y: auto;
}

.ef-ss__opt {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 8px 10px;
  border-radius: var(--radius-sm, 6px);
  cursor: pointer;
}

.ef-ss__opt.is-active {
  background: var(--surface-2);
}

.ef-ss__opt.is-selected .ef-ss__opt-label {
  color: var(--brand-700);
}

.ef-ss__opt-main {
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.ef-ss__opt-label {
  font-size: var(--fs-sm);
  font-weight: 600;
  color: var(--ink-900);
  overflow-wrap: anywhere;
}

.ef-ss__opt-meta {
  font-size: var(--fs-xs);
  color: var(--ink-500);
}

.ef-ss__check {
  color: var(--brand-600);
}

.ef-ss__empty,
.ef-ss__more {
  margin: 0;
  padding: 10px 12px;
  font-size: var(--fs-xs);
  color: var(--ink-500);
}

.ef-ss__more {
  border-top: 1px solid var(--line);
}
</style>
