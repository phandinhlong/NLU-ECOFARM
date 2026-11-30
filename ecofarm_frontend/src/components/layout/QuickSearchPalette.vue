<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'

/**
 * Bảng lệnh tra cứu nhanh (command palette).
 *
 * Lý do tồn tại: trước đây Topbar có một ô input tìm kiếm trong khi mỗi trang danh
 * sách cũng có ô tìm kiếm riêng — hai ô cùng lúc trên một màn hình, người dùng gõ
 * nhầm chỗ. Nay Topbar chỉ còn một nút mở bảng lệnh; ô tìm kiếm duy nhất nằm ở
 * trang danh sách.
 */
const props = withDefaults(defineProps<{ showTrigger?: boolean }>(), { showTrigger: true })

interface Command {
  label: string
  hint: string
  to: { name: string }
  icon: string
  keywords: string
}

const router = useRouter()

const COMMANDS: Command[] = [
  { label: 'Quản lý lô dưa', hint: 'Xem toàn bộ lô và tiến trình canh tác', to: { name: 'batches' }, icon: 'seedling', keywords: 'lo dua batch danh sach' },
  { label: 'Quản lý nhà màng', hint: 'Sổ nhà màng, toạ độ, diện tích', to: { name: 'greenhouses' }, icon: 'warehouse', keywords: 'nha mang greenhouse' },
  { label: 'Quản lý giống dưa', hint: 'Thời gian sinh trưởng, ngưỡng Brix', to: { name: 'varieties' }, icon: 'leaf', keywords: 'giong variety' },
  { label: 'Chứng nhận VietGAP', hint: 'Hiệu lực chứng nhận và cảnh báo gia hạn', to: { name: 'certificates' }, icon: 'certificate', keywords: 'chung nhan vietgap globalgap organic' },
  { label: 'Kiểm định & thu hoạch', hint: 'Đo mẫu quả, chốt thu hoạch', to: { name: 'qc-harvest' }, icon: 'clipboard-check', keywords: 'kiem dinh qc thu hoach' },
  { label: 'Duyệt nhật ký canh tác', hint: 'Xác nhận hoặc từ chối sự kiện', to: { name: 'event-review' }, icon: 'list-check', keywords: 'duyet nhat ky su kien review' },
  { label: 'Kích hoạt & in tem QR', hint: 'Chốt dữ liệu lô, neo Merkle, phát hành tem', to: { name: 'batch-activation' }, icon: 'qrcode', keywords: 'kich hoat in tem qr anchor' },
  { label: 'Lô đã xuất kho', hint: 'Tem QR và blockchain của lô đã xuất', to: { name: 'exported-batches' }, icon: 'boxes-stacked', keywords: 'lo da xuat exported' },
  { label: 'Phiếu xuất kho', hint: 'Lập phiếu, xuất kho, xác nhận đến nơi', to: { name: 'shipments' }, icon: 'truck', keywords: 'phieu xuat kho shipment' },
]

const open = ref(false)
const query = ref('')
const activeIndex = ref(0)
const inputEl = ref<HTMLInputElement | null>(null)

const normalized = computed(() => query.value.trim().toLowerCase())

const matches = computed(() => {
  if (!normalized.value) return COMMANDS.slice(0, 6)
  return COMMANDS.filter(
    (c) =>
      c.label.toLowerCase().includes(normalized.value) ||
      c.keywords.includes(normalized.value),
  ).slice(0, 6)
})

/** Nhập một mã lô: cho phép Enter để mở danh sách lô đã lọc theo mã đó. */
const looksLikeBatchCode = computed(() => /^[A-Za-z0-9-]{3,}$/.test(query.value.trim()))

const showBatchAction = computed(() => looksLikeBatchCode.value && matches.value.length === 0)

const totalOptions = computed(() => matches.value.length + (showBatchAction.value ? 1 : 0))

const focusInput = async () => {
  await nextTick()
  inputEl.value?.focus()
  inputEl.value?.select()
}

const openPalette = () => {
  open.value = true
  query.value = ''
  activeIndex.value = 0
  void focusInput()
}

const closePalette = () => {
  open.value = false
}

const go = (name: string, extraQuery?: Record<string, string>) => {
  closePalette()
  void router.push({ name, query: extraQuery })
}

const runActive = () => {
  if (showBatchAction.value) {
    go('batches', { batchCode: query.value.trim() })
    return
  }
  const target = matches.value[activeIndex.value]
  if (target) go(target.to.name)
}

const move = (delta: number) => {
  if (!totalOptions.value) return
  activeIndex.value = (activeIndex.value + delta + totalOptions.value) % totalOptions.value
}

const onKeydown = (event: KeyboardEvent) => {
  if ((event.metaKey || event.ctrlKey) && event.key.toLowerCase() === 'k') {
    event.preventDefault()
    open.value ? closePalette() : openPalette()
    return
  }
  if (!open.value) return
  if (event.key === 'Escape') {
    event.preventDefault()
    closePalette()
  } else if (event.key === 'ArrowDown') {
    event.preventDefault()
    move(1)
  } else if (event.key === 'ArrowUp') {
    event.preventDefault()
    move(-1)
  } else if (event.key === 'Enter') {
    event.preventDefault()
    runActive()
  }
}

watch(query, () => {
  activeIndex.value = 0
})

onMounted(() => window.addEventListener('keydown', onKeydown))
onBeforeUnmount(() => window.removeEventListener('keydown', onKeydown))
</script>

<template>
  <button
    v-if="props.showTrigger"
    type="button"
    class="ef-palette-trigger"
    :aria-label="'Tra cứu nhanh (Ctrl hoặc Command + K)'"
    @click="openPalette"
  >
    <FontAwesomeIcon icon="magnifying-glass" aria-hidden="true" />
    <span class="ef-palette-trigger__text">Tra cứu nhanh…</span>
    <kbd class="ef-palette-trigger__kbd">⌘K</kbd>
  </button>

  <Teleport to="body">
    <div v-if="open" class="ef-palette" role="dialog" aria-modal="true" aria-label="Tra cứu nhanh">
      <div class="ef-palette__backdrop" @click="closePalette" />
      <div class="ef-palette__panel">
        <div class="ef-palette__search">
          <FontAwesomeIcon icon="magnifying-glass" aria-hidden="true" />
          <input
            ref="inputEl"
            v-model="query"
            type="text"
            class="ef-palette__input"
            placeholder="Nhập mã lô hoặc tên màn hình…"
            aria-label="Nhập mã lô hoặc tên màn hình"
            autocomplete="off"
          />
          <kbd class="ef-palette__kbd">Esc</kbd>
        </div>

        <ul class="ef-palette__list" role="listbox">
          <li v-for="(cmd, index) in matches" :key="cmd.label">
            <button
              type="button"
              class="ef-palette__item"
              :class="{ 'is-active': index === activeIndex }"
              role="option"
              :aria-selected="index === activeIndex"
              @click="go(cmd.to.name)"
              @mouseenter="activeIndex = index"
            >
              <span class="ef-palette__icon"><FontAwesomeIcon :icon="cmd.icon" fixed-width /></span>
              <span class="ef-palette__text">
                <span class="ef-palette__label">{{ cmd.label }}</span>
                <span class="ef-palette__hint">{{ cmd.hint }}</span>
              </span>
            </button>
          </li>

          <li v-if="showBatchAction">
            <button
              type="button"
              class="ef-palette__item is-active"
              role="option"
              aria-selected="true"
              @click="go('batches', { batchCode: query.trim() })"
            >
              <span class="ef-palette__icon"><FontAwesomeIcon icon="seedling" fixed-width /></span>
              <span class="ef-palette__text">
                <span class="ef-palette__label">Tìm lô “{{ query.trim() }}”</span>
                <span class="ef-palette__hint">Mở danh sách lô đã lọc theo mã này</span>
              </span>
            </button>
          </li>

          <li v-if="!matches.length && !showBatchAction" class="ef-palette__empty">
            Không có mục nào khớp “{{ query }}”.
          </li>
        </ul>

        <div class="ef-palette__foot">
          <span class="ef-palette__foot-item">
            <kbd><FontAwesomeIcon icon="chevron-up" /></kbd>
            <kbd><FontAwesomeIcon icon="chevron-down" /></kbd>
            <span>di chuyển</span>
          </span>
          <span class="ef-palette__foot-item">
            <kbd>Enter</kbd>
            <span>mở</span>
          </span>
          <span class="ef-palette__foot-item">
            <kbd>Esc</kbd>
            <span>đóng</span>
          </span>
        </div>
      </div>
    </div>
  </Teleport>
</template>

<style scoped>
.ef-palette-trigger {
  display: inline-flex;
  align-items: center;
  gap: var(--space-2);
  min-width: 220px;
  min-height: 36px;
  padding: 0 var(--space-2) 0 var(--space-3);
  background: var(--color-surface-muted);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  color: var(--color-text-muted);
  font-size: var(--fs-sm);
  text-align: left;
  cursor: pointer;
  transition: border-color var(--transition-fast), background var(--transition-fast);
}

.ef-palette-trigger:hover {
  background: var(--bg-surface);
  border-color: var(--color-border-strong);
  color: var(--color-text-secondary);
}

.ef-palette-trigger__text {
  flex: 1 1 auto;
}

.ef-palette-trigger__kbd,
.ef-palette__kbd {
  font-size: var(--fs-2xs);
  font-weight: 700;
  line-height: 1;
  padding: 4px 6px;
  border-radius: 5px;
  border: 1px solid var(--color-border-strong);
  background: #FFFFFF;
  color: var(--color-text-muted);
}

.ef-palette {
  position: fixed;
  inset: 0;
  z-index: 2000;
  display: flex;
  align-items: flex-start;
  justify-content: center;
  padding: 12vh var(--space-4) var(--space-4);
}

.ef-palette__backdrop {
  position: absolute;
  inset: 0;
  background: rgba(15, 23, 42, 0.45);
}

.ef-palette__panel {
  position: relative;
  width: 100%;
  max-width: 560px;
  background: #FFFFFF;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  box-shadow: 0 20px 48px rgba(15, 23, 42, 0.22);
  overflow: hidden;
}

.ef-palette__search {
  display: flex;
  align-items: center;
  gap: var(--space-3);
  padding: var(--space-3) var(--space-4);
  border-bottom: 1px solid var(--color-border);
  color: var(--color-text-muted);
}

.ef-palette__input {
  flex: 1 1 auto;
  border: 0;
  outline: 0;
  font-size: var(--fs-md);
  color: var(--color-text-primary);
  background: transparent;
}

.ef-palette__list {
  list-style: none;
  margin: 0;
  padding: var(--space-2);
  max-height: 52vh;
  overflow-y: auto;
}

.ef-palette__item {
  display: flex;
  align-items: center;
  gap: var(--space-3);
  width: 100%;
  padding: var(--space-2) var(--space-3);
  border: 0;
  border-radius: var(--radius-md);
  background: transparent;
  text-align: left;
  cursor: pointer;
}

.ef-palette__item.is-active {
  background: var(--color-primary-teal-soft);
}

.ef-palette__icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  border-radius: var(--radius-md);
  background: var(--tech-soft);
  color: var(--tech-600);
  flex-shrink: 0;
}

.ef-palette__text {
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.ef-palette__label {
  font-size: var(--fs-sm);
  font-weight: 600;
  color: var(--color-text-primary);
}

.ef-palette__hint {
  font-size: var(--fs-xs);
  color: var(--color-text-muted);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.ef-palette__empty {
  padding: var(--space-4);
  font-size: var(--fs-sm);
  color: var(--color-text-muted);
  text-align: center;
}

.ef-palette__foot {
  display: flex;
  gap: var(--space-4);
  padding: var(--space-2) var(--space-4);
  border-top: 1px solid var(--color-border);
  background: var(--color-surface-muted);
  font-size: var(--fs-2xs);
  color: var(--color-text-muted);
}

.ef-palette__foot-item {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.ef-palette__foot kbd {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 20px;
  height: 19px;
  padding: 0 5px;
  border-radius: 5px;
  border: 1px solid var(--color-border-strong);
  border-bottom-width: 2px;
  background: #FFFFFF;
  color: var(--color-text-secondary);
  font-size: var(--fs-2xs);
  font-weight: 700;
  font-family: inherit;
  line-height: 1;
}

.ef-palette__foot kbd svg {
  font-size: 9px;
}

@media (max-width: 575.98px) {
  .ef-palette {
    padding-top: 8vh;
  }

  .ef-palette-trigger {
    min-width: 0;
    border: 0;
    background: transparent;
    padding: 0 var(--space-2);
  }

  .ef-palette-trigger__text,
  .ef-palette-trigger__kbd {
    display: none;
  }
}
</style>
