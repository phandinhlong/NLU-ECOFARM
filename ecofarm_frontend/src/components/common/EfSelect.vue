<script setup lang="ts">
/**
 * Ô chọn thống nhất của dự án — KHÔNG dùng thẻ <select> gốc.
 *
 * Vì sao: danh sách xổ xuống của trình duyệt (và lịch của <input type="date">)
 * được vẽ ở toạ độ hệ điều hành; khi ô nằm trong Modal (có transform /
 * backdrop-filter) hoặc trên khung hình nhỏ, trình duyệt đặt nó lệch hẳn ra
 * ngoài khung. Ở đây danh sách được Teleport ra <body>, định vị bằng
 * getBoundingClientRect (position: fixed) nên luôn bám đúng ô, rộng đúng bằng ô,
 * cao tối đa 320px và tự lật lên trên khi phía dưới không đủ chỗ.
 *
 * Có tìm kiếm tự động khi danh sách > 8 dòng (bỏ dấu tiếng Việt), điều khiển
 * bằng bàn phím, hỗ trợ nhóm và xoá lựa chọn.
 */
import { computed, nextTick, onBeforeUnmount, ref, watch } from 'vue'
import { FontAwesomeIcon } from '@fortawesome/vue-fontawesome'

export interface EfSelectOption {
  /** boolean cho các cờ như "Đang sử dụng" / "Đã xóa". */
  value: string | number | boolean
  label: string
  meta?: string
  disabled?: boolean
  group?: string
}

const props = withDefaults(
  defineProps<{
    modelValue: string | number | boolean | null | (string | number)[]
    options: EfSelectOption[]
    placeholder?: string
    label?: string
    hint?: string
    error?: string
    disabled?: boolean
    size?: 'sm' | 'default'
    /** Mặc định: bật khi danh sách dài hơn 8 dòng. */
    searchable?: boolean
    clearable?: boolean
    /** Chọn nhiều: modelValue là mảng giá trị, mỗi dòng có ô đánh dấu. */
    multiple?: boolean
    id?: string
  }>(),
  {
    placeholder: 'Chọn…',
    label: '',
    hint: '',
    error: '',
    disabled: false,
    size: 'default',
    searchable: undefined,
    clearable: false,
    multiple: false,
    id: undefined,
  },
)

const emit = defineEmits<{
  (e: 'update:modelValue', value: string | number | boolean | null | (string | number)[]): void
}>()

const triggerRef = ref<HTMLButtonElement | null>(null)
const popRef = ref<HTMLElement | null>(null)
const searchRef = ref<HTMLInputElement | null>(null)

const open = ref(false)
const keyword = ref('')
const activeIndex = ref(0)
/**
 * Neo popup theo `top` khi xổ xuống và theo `bottom` khi lật lên — nếu luôn dùng
 * `top` thì popup lật lên sẽ hụt chiều cao dự phóng và rời khỏi ô ~35px.
 */
const anchor = ref<{
  top?: number
  bottom?: number
  left: number
  width: number
  maxHeight: number
  placement: 'bottom' | 'top'
}>({ top: 0, left: 0, width: 0, maxHeight: 320, placement: 'bottom' })

const selectedValues = computed<(string | number)[]>(() => {
  if (!props.multiple) return []
  return Array.isArray(props.modelValue) ? props.modelValue : []
})

const isChecked = (value: string | number | boolean) =>
  selectedValues.value.includes(value as string | number)

const selected = computed(() =>
  props.multiple ? null : (props.options.find((o) => o.value === props.modelValue) ?? null),
)

/** Nhãn khi chọn nhiều: tên khi chọn 1, còn lại là "N mục đã chọn". */
const selectedLabel = computed(() => {
  if (!props.multiple) return ''
  const labels = props.options.filter((o) => isChecked(o.value)).map((o) => o.label)
  if (!labels.length) return ''
  return labels.length === 1 ? (labels[0] as string) : `${labels.length} mục đã chọn`
})
const withSearch = computed(() => props.searchable ?? props.options.length > 8)

/** Bỏ dấu tiếng Việt để "da kiem dinh" vẫn tìm ra "Đạt kiểm định". */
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

const grouped = computed(() => {
  const rows: { group: string | null; options: EfSelectOption[] }[] = []
  for (const option of filtered.value) {
    const group = option.group ?? null
    const last = rows[rows.length - 1]
    if (last && last.group === group) last.options.push(option)
    else rows.push({ group, options: [option] })
  }
  return rows
})

/** Danh sách phẳng để điều hướng bằng bàn phím. */
const flat = computed(() => filtered.value.filter((o) => !o.disabled))

const measure = () => {
  const trigger = triggerRef.value
  if (!trigger) return
  const rect = trigger.getBoundingClientRect()
  const gap = 6
  const spaceBelow = window.innerHeight - rect.bottom - gap - 12
  const spaceAbove = rect.top - gap - 12
  const placement = spaceBelow >= 180 || spaceBelow >= spaceAbove ? 'bottom' : 'top'
  const left = Math.min(Math.max(8, rect.left), Math.max(8, window.innerWidth - rect.width - 8))
  const width = Math.min(rect.width, window.innerWidth - 16)
  anchor.value =
    placement === 'bottom'
      ? { top: rect.bottom + gap, left, width, maxHeight: Math.max(160, Math.min(320, spaceBelow)), placement }
      : {
          bottom: window.innerHeight - rect.top + gap,
          left,
          width,
          maxHeight: Math.max(160, Math.min(320, spaceAbove)),
          placement,
        }
}

const openPanel = async () => {
  if (props.disabled) return
  open.value = true
  keyword.value = ''
  activeIndex.value = Math.max(
    0,
    flat.value.findIndex((o) => o.value === props.modelValue),
  )
  await nextTick()
  measure()
  if (withSearch.value) searchRef.value?.focus()
}

const close = () => {
  open.value = false
  keyword.value = ''
}

const toggle = () => (open.value ? close() : openPanel())

const choose = (option: EfSelectOption) => {
  if (option.disabled) return
  if (props.multiple) {
    const next = [...selectedValues.value]
    const at = next.findIndex((v) => v === option.value)
    if (at >= 0) next.splice(at, 1)
    else next.push(option.value as string | number)
    emit('update:modelValue', next)
    return
  }
  emit('update:modelValue', option.value)
  close()
  triggerRef.value?.focus()
}

const clear = () => {
  emit('update:modelValue', props.multiple ? [] : null)
  close()
}

const move = (delta: number) => {
  if (!flat.value.length) return
  activeIndex.value = (activeIndex.value + delta + flat.value.length) % flat.value.length
  nextTick(() => {
    const el = document.getElementById(`ef-select-opt-${activeIndex.value}`)
    el?.scrollIntoView({ block: 'nearest' })
  })
}

const onSearchKeydown = (event: KeyboardEvent) => {
  if (event.key === 'ArrowDown') {
    event.preventDefault()
    move(1)
  } else if (event.key === 'ArrowUp') {
    event.preventDefault()
    move(-1)
  } else if (event.key === 'Enter') {
    event.preventDefault()
    const option = flat.value[activeIndex.value]
    if (option) choose(option)
  } else if (event.key === 'Escape') {
    event.preventDefault()
    close()
  }
}

const onTriggerKeydown = (event: KeyboardEvent) => {
  if (event.key === 'ArrowDown' || event.key === 'Enter' || event.key === ' ') {
    event.preventDefault()
    openPanel()
  } else if (event.key === 'Escape') {
    close()
  }
}

const onDocPointer = (event: Event) => {
  const target = event.target as Node
  if (popRef.value?.contains(target) || triggerRef.value?.contains(target)) return
  close()
}

const onViewportChange = () => {
  if (open.value) measure()
}

watch(open, (isOpen) => {
  if (isOpen) {
    document.addEventListener('mousedown', onDocPointer, true)
    window.addEventListener('scroll', onViewportChange, true)
    window.addEventListener('resize', onViewportChange)
  } else {
    document.removeEventListener('mousedown', onDocPointer, true)
    window.removeEventListener('scroll', onViewportChange, true)
    window.removeEventListener('resize', onViewportChange)
  }
})

watch(keyword, () => {
  activeIndex.value = 0
})

onBeforeUnmount(() => {
  document.removeEventListener('mousedown', onDocPointer, true)
  window.removeEventListener('scroll', onViewportChange, true)
  window.removeEventListener('resize', onViewportChange)
})
</script>

<template>
  <div class="ef-select" :class="{ 'is-disabled': disabled, 'is-sm': size === 'sm' }">
    <button
      :id="id"
      ref="triggerRef"
      type="button"
      class="ef-select__trigger"
      :class="{ 'is-open': open, 'is-error': !!error }"
      :disabled="disabled"
      :aria-expanded="open"
      :aria-label="label || placeholder"
      aria-haspopup="listbox"
      @click="toggle"
      @keydown="onTriggerKeydown"
    >
      <span class="ef-select__value">
        <span v-if="multiple && selectedLabel" class="ef-select__label">{{ selectedLabel }}</span>
        <span v-else-if="selected" class="ef-select__label">{{ selected.label }}</span>
        <span v-else class="ef-select__placeholder">{{ placeholder }}</span>
        <span v-if="!multiple && selected?.meta" class="ef-select__meta">{{ selected.meta }}</span>
      </span>

      <span
        v-if="clearable && (selected || (multiple && selectedLabel)) && !disabled"
        class="ef-select__clear-wrap"
      >
        <button
          type="button"
          class="ef-select__clear"
          aria-label="Bỏ lựa chọn"
          @click.stop="clear"
        >
          <FontAwesomeIcon icon="xmark" aria-hidden="true" />
        </button>
      </span>

      <FontAwesomeIcon
        :icon="open ? 'chevron-up' : 'chevron-down'"
        class="ef-select__caret"
        aria-hidden="true"
      />
    </button>

    <Teleport to="body">
      <div
        v-if="open"
        ref="popRef"
        class="ef-select__pop"
        :style="{
          top: anchor.top !== undefined ? `${anchor.top}px` : undefined,
          bottom: anchor.bottom !== undefined ? `${anchor.bottom}px` : undefined,
          left: `${anchor.left}px`,
          width: `${anchor.width}px`,
          maxHeight: `${anchor.maxHeight}px`,
        }"
        :data-placement="anchor.placement"
        @keydown="onSearchKeydown"
      >
        <div v-if="withSearch" class="ef-select__search">
          <FontAwesomeIcon icon="magnifying-glass" aria-hidden="true" />
          <input
            ref="searchRef"
            v-model="keyword"
            type="search"
            class="ef-select__input"
            :placeholder="`Tìm ${(label || placeholder).toLowerCase()}…`"
            :aria-label="`Tìm ${(label || placeholder).toLowerCase()}`"
          />
          <span class="ef-select__count">{{ filtered.length }}</span>
        </div>

        <ul v-if="filtered.length" class="ef-select__list" role="listbox" :aria-label="label || placeholder">
          <template v-for="block in grouped" :key="block.group ?? 'default'">
            <li v-if="block.group" class="ef-select__group" role="presentation">{{ block.group }}</li>
            <li
              v-for="option in block.options"
              :id="`ef-select-opt-${flat.findIndex((o) => o.value === option.value)}`"
              :key="String(option.value)"
              role="option"
              :aria-selected="multiple ? isChecked(option.value) : option.value === modelValue"
              class="ef-select__opt"
              :class="{
                'is-active': flat[activeIndex]?.value === option.value,
                'is-selected': multiple ? isChecked(option.value) : option.value === modelValue,
                'is-disabled': option.disabled,
              }"
              @click="choose(option)"
              @mouseenter="activeIndex = Math.max(0, flat.findIndex((o) => o.value === option.value))"
            >
              <span class="ef-select__opt-main">
                <span class="ef-select__opt-label">{{ option.label }}</span>
                <span v-if="option.meta" class="ef-select__opt-meta">{{ option.meta }}</span>
              </span>
              <FontAwesomeIcon
                v-if="multiple ? isChecked(option.value) : option.value === modelValue"
                icon="check"
                class="ef-select__check"
                aria-hidden="true"
              />
            </li>
          </template>
        </ul>

        <p v-else class="ef-select__empty">Không tìm thấy — thử từ khoá khác.</p>
      </div>
    </Teleport>

    <p v-if="error" class="ef-error">{{ error }}</p>
    <p v-else-if="hint" class="ef-help">{{ hint }}</p>
  </div>
</template>

<style scoped>
.ef-select {
  position: relative;
  min-width: 0;
}

.ef-select__trigger {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  width: 100%;
  min-height: 42px;
  padding: 6px 12px;
  border: 1px solid var(--line-strong);
  border-radius: var(--radius-md);
  background: var(--surface);
  color: var(--ink-900);
  text-align: left;
  cursor: pointer;
}

.ef-select.is-sm .ef-select__trigger {
  min-height: 36px;
  padding: 4px 10px;
  font-size: var(--fs-sm);
}

.ef-select__trigger.is-open {
  border-color: var(--brand-600);
  box-shadow: 0 0 0 3px color-mix(in srgb, var(--brand-600) 16%, transparent);
}

.ef-select__trigger.is-error {
  border-color: var(--danger-600, var(--color-risk-high-hover));
}

.ef-select__trigger:disabled {
  background: var(--surface-2);
  color: var(--ink-500);
  cursor: not-allowed;
}

.ef-select__value {
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.ef-select__label {
  font-size: var(--fs-sm);
  font-weight: 600;
  overflow-wrap: anywhere;
}

.ef-select__placeholder {
  font-size: var(--fs-sm);
  color: var(--ink-500);
}

.ef-select__meta {
  font-size: var(--fs-xs);
  color: var(--ink-500);
  overflow-wrap: anywhere;
}

.ef-select__caret {
  flex-shrink: 0;
  font-size: 0.68rem;
  color: var(--ink-500);
}

.ef-select__clear-wrap {
  display: inline-flex;
  flex-shrink: 0;
}

.ef-select__clear {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 20px;
  height: 20px;
  border: 0;
  border-radius: 50%;
  background: var(--surface-2);
  color: var(--ink-500);
}

/* Popup được Teleport ra <body>: position fixed, toạ độ lấy từ ô chọn. */
.ef-select__pop {
  position: fixed;
  z-index: var(--z-popover, 80);
  display: flex;
  flex-direction: column;
  overflow: hidden;
  border: 1px solid var(--line-strong);
  border-radius: var(--radius-md);
  background: var(--surface);
  box-shadow: var(--shadow-lg);
}

.ef-select__search {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 10px;
  border-bottom: 1px solid var(--line);
  color: var(--ink-500);
}

.ef-select__input {
  flex: 1 1 auto;
  min-width: 0;
  border: 0;
  outline: none;
  background: transparent;
  color: var(--ink-900);
  font-size: var(--fs-sm);
}

.ef-select__count {
  font-size: var(--fs-xs);
  color: var(--ink-500);
}

.ef-select__list {
  margin: 0;
  padding: 4px;
  list-style: none;
  overflow-y: auto;
  overscroll-behavior: contain;
  -webkit-overflow-scrolling: touch;
}

.ef-select__group {
  padding: 6px 10px 2px;
  font-size: var(--fs-2xs);
  font-weight: 700;
  letter-spacing: 0.04em;
  text-transform: uppercase;
  color: var(--ink-500);
}

.ef-select__opt {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  min-height: 40px;
  padding: 8px 10px;
  border-radius: var(--radius-sm, 6px);
  cursor: pointer;
}

.ef-select__opt.is-active {
  background: var(--surface-2);
}

.ef-select__opt.is-selected .ef-select__opt-label {
  color: var(--brand-700);
}

.ef-select__opt.is-disabled {
  opacity: 0.5;
  cursor: not-allowed;
}

.ef-select__opt-main {
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.ef-select__opt-label {
  font-size: var(--fs-sm);
  font-weight: 600;
  color: var(--ink-900);
  overflow-wrap: anywhere;
}

.ef-select__opt-meta {
  font-size: var(--fs-xs);
  color: var(--ink-500);
  overflow-wrap: anywhere;
}

.ef-select__check {
  flex-shrink: 0;
  color: var(--brand-600);
}

.ef-select__empty {
  margin: 0;
  padding: 12px;
  font-size: var(--fs-xs);
  color: var(--ink-500);
}
</style>
