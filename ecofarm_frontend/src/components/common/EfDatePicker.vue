<script setup lang="ts">
/**
 * Ô chọn ngày thống nhất — thay <input type="date"> của trình duyệt.
 *
 * Lịch của trình duyệt bị vẽ ở toạ độ hệ điều hành nên nằm trong Modal (có
 * transform / backdrop-filter) hoặc ở khung hình nhỏ thì văng ra ngoài khung.
 * Ở đây lịch được Teleport ra <body> và định vị bằng getBoundingClientRect.
 *
 * Giá trị trao đổi với bên ngoài luôn là ISO `YYYY-MM-DD` (hoặc
 * `YYYY-MM-DDTHH:mm` khi `mode="datetime"`); trên giao diện hiển thị
 * `dd/MM/yyyy` (và `dd/MM/yyyy HH:mm`) theo chuẩn Việt Nam.
 */
import { computed, nextTick, onBeforeUnmount, ref, watch } from 'vue'
import { FontAwesomeIcon } from '@fortawesome/vue-fontawesome'

const props = withDefaults(
  defineProps<{
    /** ISO: `YYYY-MM-DD`, hoặc `YYYY-MM-DDTHH:mm` khi mode = datetime. */
    modelValue: string | null
    mode?: 'date' | 'datetime'
    placeholder?: string
    label?: string
    hint?: string
    error?: string
    disabled?: boolean
    size?: 'sm' | 'default'
    min?: string
    max?: string
    id?: string
    clearable?: boolean
  }>(),
  {
    mode: 'date',
    placeholder: 'dd/mm/yyyy',
    label: '',
    hint: '',
    error: '',
    disabled: false,
    size: 'default',
    min: '',
    max: '',
    id: undefined,
    clearable: true,
  },
)

const emit = defineEmits<{ (e: 'update:modelValue', value: string | null): void }>()

const triggerRef = ref<HTMLButtonElement | null>(null)
const popRef = ref<HTMLElement | null>(null)
const open = ref(false)
/** Neo theo `top` khi xổ xuống, theo `bottom` khi lật lên — lịch cao ~320px nên
 *  nếu chỉ dùng `top` thì khi lật lên lịch sẽ cách ô một khoảng lớn. */
const anchor = ref<{
  top?: number
  bottom?: number
  left: number
  width: number
  placement: 'bottom' | 'top'
}>({ top: 0, left: 0, width: 0, placement: 'bottom' })

const pad = (n: number) => String(n).padStart(2, '0')

/** Tách giá trị ISO thành phần ngày/giờ, không dùng Date() để khỏi lệch múi giờ. */
const parse = (value: string | null) => {
  if (!value) return null
  const [datePart, timePart] = value.split('T')
  if (!datePart) return null
  const parts = datePart.split('-').map(Number)
  const [y, m, d] = [parts[0] ?? 0, parts[1] ?? 0, parts[2] ?? 0]
  if (!y || !m || !d) return null
  const [hh, mm] = (timePart ?? '').split(':')
  return { y, m, d, hh: hh ? Number(hh) : 0, mm: mm ? Number(mm) : 0 }
}

const current = computed(() => parse(props.modelValue))

/** Tháng đang xem trong lịch (1–12). */
const view = ref({ y: new Date().getFullYear(), m: new Date().getMonth() + 1 })

watch(
  () => props.modelValue,
  (value) => {
    const parsed = parse(value)
    if (parsed) view.value = { y: parsed.y, m: parsed.m }
  },
  { immediate: true },
)

const display = computed(() => {
  const v = current.value
  if (!v) return ''
  const date = `${pad(v.d)}/${pad(v.m)}/${v.y}`
  return props.mode === 'datetime' ? `${date} ${pad(v.hh)}:${pad(v.mm)}` : date
})

const WEEKDAYS = ['T2', 'T3', 'T4', 'T5', 'T6', 'T7', 'CN']

/** 6 hàng × 7 cột, tuần bắt đầu thứ Hai. */
const weeks = computed(() => {
  const { y, m } = view.value
  const first = new Date(y, m - 1, 1)
  const offset = (first.getDay() + 6) % 7
  const daysInMonth = new Date(y, m, 0).getDate()
  const cells: { day: number; date: string }[] = []
  for (let i = 0; i < offset; i += 1) cells.push({ day: 0, date: '' })
  for (let day = 1; day <= daysInMonth; day += 1) {
    cells.push({ day, date: `${y}-${pad(m)}-${pad(day)}` })
  }
  while (cells.length % 7 !== 0) cells.push({ day: 0, date: '' })
  const rows = []
  for (let i = 0; i < cells.length; i += 7) rows.push(cells.slice(i, i + 7))
  return rows
})

const monthLabel = computed(() => `Tháng ${view.value.m}/${view.value.y}`)

const todayIso = () => {
  const now = new Date()
  return `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}`
}

const shiftMonth = (delta: number) => {
  let m = view.value.m + delta
  let y = view.value.y
  if (m < 1) {
    m = 12
    y -= 1
  } else if (m > 12) {
    m = 1
    y += 1
  }
  view.value = { y, m }
}

const isDisabledDate = (iso: string) => {
  if (!iso) return true
  if (props.min && iso < props.min.slice(0, 10)) return true
  if (props.max && iso > props.max.slice(0, 10)) return true
  return false
}

const measure = () => {
  const trigger = triggerRef.value
  if (!trigger) return
  const rect = trigger.getBoundingClientRect()
  const gap = 6
  const height = props.mode === 'datetime' ? 372 : 336
  const width = Math.max(rect.width, 288)
  const spaceBelow = window.innerHeight - rect.bottom - gap - 12
  const placement = spaceBelow >= height || spaceBelow >= rect.top ? 'bottom' : 'top'
  const left = Math.min(Math.max(8, rect.left), Math.max(8, window.innerWidth - width - 8))
  anchor.value =
    placement === 'bottom'
      ? { top: rect.bottom + gap, left, width, placement }
      : { bottom: window.innerHeight - rect.top + gap, left, width, placement }
}

const openPanel = async () => {
  if (props.disabled) return
  open.value = true
  const parsed = parse(props.modelValue)
  const base = parsed ?? { y: new Date().getFullYear(), m: new Date().getMonth() + 1 }
  view.value = { y: base.y, m: base.m }
  await nextTick()
  measure()
}

const close = () => (open.value = false)
const toggle = () => (open.value ? close() : openPanel())

const time = ref({ hh: '00', mm: '00' })

watch(
  () => props.modelValue,
  (value) => {
    const parsed = parse(value)
    time.value = {
      hh: pad(parsed?.hh ?? 0),
      mm: pad(parsed?.mm ?? 0),
    }
  },
  { immediate: true },
)

const pick = (iso: string) => {
  if (isDisabledDate(iso)) return
  if (props.mode === 'datetime') {
    emit('update:modelValue', `${iso}T${time.value.hh}:${time.value.mm}`)
    return
  }
  emit('update:modelValue', iso)
  close()
}

const commitTime = () => {
  const base = props.modelValue?.slice(0, 10) ?? todayIso()
  emit('update:modelValue', `${base}T${time.value.hh}:${time.value.mm}`)
}

const pickToday = () => {
  const iso = todayIso()
  if (isDisabledDate(iso)) return
  pick(iso)
  if (props.mode === 'date') close()
}

const clear = () => {
  emit('update:modelValue', null)
  close()
}

const onDocPointer = (event: Event) => {
  const target = event.target as Node
  if (popRef.value?.contains(target) || triggerRef.value?.contains(target)) return
  close()
}

const onViewportChange = () => {
  if (open.value) measure()
}

const onKeydown = (event: KeyboardEvent) => {
  if (event.key === 'Escape') close()
}

watch(open, (isOpen) => {
  if (isOpen) {
    document.addEventListener('mousedown', onDocPointer, true)
    document.addEventListener('keydown', onKeydown)
    window.addEventListener('scroll', onViewportChange, true)
    window.addEventListener('resize', onViewportChange)
  } else {
    document.removeEventListener('mousedown', onDocPointer, true)
    document.removeEventListener('keydown', onKeydown)
    window.removeEventListener('scroll', onViewportChange, true)
    window.removeEventListener('resize', onViewportChange)
  }
})

onBeforeUnmount(() => {
  document.removeEventListener('mousedown', onDocPointer, true)
  document.removeEventListener('keydown', onKeydown)
  window.removeEventListener('scroll', onViewportChange, true)
  window.removeEventListener('resize', onViewportChange)
})
</script>

<template>
  <div class="ef-date" :class="{ 'is-disabled': disabled, 'is-sm': size === 'sm' }">
    <button
      :id="id"
      ref="triggerRef"
      type="button"
      class="ef-date__trigger"
      :class="{ 'is-open': open, 'is-error': !!error }"
      :disabled="disabled"
      :aria-expanded="open"
      :aria-label="label || placeholder"
      @click="toggle"
    >
      <span class="ef-date__value" :class="{ 'is-empty': !display }">
        {{ display || placeholder }}
      </span>
      <FontAwesomeIcon icon="calendar-days" class="ef-date__icon" aria-hidden="true" />
    </button>

    <Teleport to="body">
      <div
        v-if="open"
        ref="popRef"
        class="ef-date__pop"
        :style="{
          top: anchor.top !== undefined ? `${anchor.top}px` : undefined,
          bottom: anchor.bottom !== undefined ? `${anchor.bottom}px` : undefined,
          left: `${anchor.left}px`,
          width: `${anchor.width}px`,
        }"
        :data-placement="anchor.placement"
      >
        <div class="ef-date__head">
          <button type="button" class="ef-date__nav" aria-label="Tháng trước" @click="shiftMonth(-1)">
            <FontAwesomeIcon icon="chevron-left" aria-hidden="true" />
          </button>
          <span class="ef-date__month">{{ monthLabel }}</span>
          <button type="button" class="ef-date__nav" aria-label="Tháng sau" @click="shiftMonth(1)">
            <FontAwesomeIcon icon="chevron-right" aria-hidden="true" />
          </button>
        </div>

        <div class="ef-date__weekdays" aria-hidden="true">
          <span v-for="day in WEEKDAYS" :key="day">{{ day }}</span>
        </div>

        <div class="ef-date__grid" role="grid">
          <template v-for="(week, wi) in weeks" :key="wi">
            <button
              v-for="(cell, ci) in week"
              :key="`${wi}-${ci}`"
              type="button"
              class="ef-date__day"
              :class="{
                'is-empty': !cell.day,
                'is-today': cell.date === todayIso(),
                'is-selected': cell.date === modelValue?.slice(0, 10),
                'is-disabled': cell.day ? isDisabledDate(cell.date) : true,
              }"
              :tabindex="cell.day ? 0 : -1"
              :aria-label="cell.day ? `${cell.day}/${view.m}/${view.y}` : undefined"
              @click="cell.day && pick(cell.date)"
            >
              {{ cell.day || '' }}
            </button>
          </template>
        </div>

        <div v-if="mode === 'datetime'" class="ef-date__time">
          <span class="ef-date__time-label">Giờ</span>
          <input
            v-model="time.hh"
            type="number"
            min="0"
            max="23"
            class="ef-date__time-input"
            aria-label="Giờ"
            @change="commitTime"
          />
          <span>:</span>
          <input
            v-model="time.mm"
            type="number"
            min="0"
            max="59"
            class="ef-date__time-input"
            aria-label="Phút"
            @change="commitTime"
          />
        </div>

        <div class="ef-date__foot">
          <button type="button" class="ef-date__link" @click="pickToday">Hôm nay</button>
          <button v-if="clearable" type="button" class="ef-date__link" @click="clear">Xoá</button>
        </div>
      </div>
    </Teleport>

    <p v-if="error" class="ef-error">{{ error }}</p>
    <p v-else-if="hint" class="ef-help">{{ hint }}</p>
  </div>
</template>

<style scoped>
.ef-date {
  position: relative;
  min-width: 0;
}

.ef-date__trigger {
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

.ef-date.is-sm .ef-date__trigger {
  min-height: 36px;
  padding: 4px 10px;
  font-size: var(--fs-sm);
}

.ef-date__trigger.is-open {
  border-color: var(--brand-600);
  box-shadow: 0 0 0 3px color-mix(in srgb, var(--brand-600) 16%, transparent);
}

.ef-date__trigger.is-error {
  border-color: var(--color-risk-high-hover);
}

.ef-date__trigger:disabled {
  background: var(--surface-2);
  color: var(--ink-500);
  cursor: not-allowed;
}

.ef-date__value {
  font-size: var(--fs-sm);
  font-weight: 600;
  font-variant-numeric: tabular-nums;
}

.ef-date__value.is-empty {
  font-weight: 400;
  color: var(--ink-500);
}

.ef-date__icon {
  flex-shrink: 0;
  color: var(--ink-500);
}

.ef-date__pop {
  position: fixed;
  z-index: var(--z-popover, 80);
  padding: 10px;
  border: 1px solid var(--line-strong);
  border-radius: var(--radius-md);
  background: var(--surface);
  box-shadow: var(--shadow-lg);
}

.ef-date__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-bottom: 8px;
}

.ef-date__month {
  font-size: var(--fs-sm);
  font-weight: 700;
  color: var(--ink-900);
}

.ef-date__nav {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  border: 1px solid var(--line);
  border-radius: var(--radius-sm, 6px);
  background: var(--surface);
  color: var(--ink-700);
}

.ef-date__weekdays,
.ef-date__grid {
  display: grid;
  grid-template-columns: repeat(7, 1fr);
  gap: 2px;
}

.ef-date__weekdays {
  margin-bottom: 4px;
  font-size: var(--fs-2xs);
  font-weight: 700;
  color: var(--ink-500);
  text-align: center;
}

.ef-date__grid {
  grid-auto-rows: 34px;
}

.ef-date__day {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border: 0;
  border-radius: var(--radius-sm, 6px);
  background: transparent;
  color: var(--ink-900);
  font-size: var(--fs-sm);
  font-variant-numeric: tabular-nums;
  cursor: pointer;
}

.ef-date__day:hover:not(.is-disabled):not(.is-empty) {
  background: var(--surface-2);
}

.ef-date__day.is-today {
  box-shadow: inset 0 0 0 1px var(--brand-400, var(--brand-600));
}

.ef-date__day.is-selected {
  background: var(--brand-600);
  color: #fff;
  font-weight: 700;
}

.ef-date__day.is-disabled,
.ef-date__day.is-empty {
  color: var(--ink-400, var(--ink-500));
  opacity: 0.45;
  cursor: default;
}

.ef-date__time {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-top: 8px;
  padding-top: 8px;
  border-top: 1px solid var(--line);
}

.ef-date__time-label {
  font-size: var(--fs-xs);
  color: var(--ink-500);
}

.ef-date__time-input {
  width: 56px;
  min-height: 34px;
  padding: 4px 8px;
  border: 1px solid var(--line-strong);
  border-radius: var(--radius-sm, 6px);
  background: var(--surface);
  color: var(--ink-900);
  font-size: var(--fs-sm);
  text-align: center;
}

.ef-date__foot {
  display: flex;
  justify-content: space-between;
  gap: 8px;
  margin-top: 8px;
  padding-top: 8px;
  border-top: 1px solid var(--line);
}

.ef-date__link {
  border: 0;
  background: none;
  color: var(--brand-700);
  font-size: var(--fs-sm);
  font-weight: 600;
  cursor: pointer;
}
</style>
