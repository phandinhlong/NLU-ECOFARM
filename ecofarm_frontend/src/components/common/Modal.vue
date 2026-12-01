<script setup lang="ts">
import { ref, onMounted, onUnmounted, watch, nextTick, computed } from 'vue'

interface ModalProps {
  modelValue: boolean
  title?: string
  maxWidth?: string
  closeOnBackdrop?: boolean
  closeOnEscape?: boolean
  showCloseButton?: boolean
}

interface ModalEmits {
  (e: 'update:modelValue', value: boolean): void
  (e: 'close'): void
}

const props = withDefaults(defineProps<ModalProps>(), {
  title: '',
  maxWidth: '640px',
  closeOnBackdrop: true,
  closeOnEscape: true,
  showCloseButton: true,
})

const emit = defineEmits<ModalEmits>()

const modalRef = ref<HTMLElement | null>(null)
const previousActiveElement = ref<HTMLElement | null>(null)
const focusableElements = ref<HTMLElement[]>([])
const isAnimating = ref(false)

const modalStyles = computed(() => ({
  maxWidth: props.maxWidth,
}))

const updateFocusableElements = () => {
  if (!modalRef.value) return
  const selector = 'button, [href], input, select, textarea, [tabindex]:not([tabindex="-1"])'
  focusableElements.value = Array.from(modalRef.value.querySelectorAll<HTMLElement>(selector))
    .filter((el) => !el.hasAttribute('disabled') && el.offsetParent !== null)
}

const handleKeyDown = (event: KeyboardEvent) => {
  if (!props.modelValue || isAnimating.value) return

  if (event.key === 'Escape' && props.closeOnEscape) {
    event.preventDefault()
    close()
    return
  }

  if (event.key !== 'Tab') return

  updateFocusableElements()
  if (focusableElements.value.length === 0) return

  const firstElement = focusableElements.value[0]
  const lastElement = focusableElements.value[focusableElements.value.length - 1]

  if (event.shiftKey) {
    if (document.activeElement === firstElement) {
      event.preventDefault()
      lastElement?.focus()
    }
  } else {
    if (document.activeElement === lastElement) {
      event.preventDefault()
      firstElement?.focus()
    }
  }
}

const handleBackdropClick = (event: MouseEvent) => {
  if (!props.closeOnBackdrop) return
  if (event.target === event.currentTarget) {
    close()
  }
}

const close = () => {
  if (isAnimating.value) return
  isAnimating.value = true
  emit('update:modelValue', false)
  emit('close')

  setTimeout(() => {
    isAnimating.value = false
    if (previousActiveElement.value && typeof previousActiveElement.value.focus === 'function') {
      previousActiveElement.value.focus()
    }
    previousActiveElement.value = null
  }, 150)
}

const handleCloseButtonClick = () => {
  close()
}

onMounted(() => {
  if (props.modelValue) {
    previousActiveElement.value = document.activeElement as HTMLElement
    updateFocusableElements()
    nextTick(() => {
      const firstFocusable = focusableElements.value[0]
      if (firstFocusable) {
        firstFocusable.focus()
      } else if (modalRef.value) {
        modalRef.value.focus()
      }
    })
  }
})

watch(
  () => props.modelValue,
  (newValue) => {
    if (newValue) {
      previousActiveElement.value = document.activeElement as HTMLElement
      updateFocusableElements()
      nextTick(() => {
        const firstFocusable = focusableElements.value[0]
        if (firstFocusable) {
          firstFocusable.focus()
        } else if (modalRef.value) {
          modalRef.value.focus()
        }
      })
    } else if (previousActiveElement.value) {
      previousActiveElement.value.focus()
      previousActiveElement.value = null
    }
  }
)

onUnmounted(() => {
  document.removeEventListener('keydown', handleKeyDown)
})

document.addEventListener('keydown', handleKeyDown)
</script>

<template>
  <Teleport to="body">
    <div
      v-show="modelValue"
      class="modal-overlay"
      role="dialog"
      aria-modal="true"
      :aria-labelledby="title ? 'modal-title' : undefined"
      @click="handleBackdropClick"
      @keydown="handleKeyDown"
    >
      <div
        ref="modalRef"
        class="modal-dialog"
        :style="modalStyles"
        tabindex="-1"
      >
        <header v-if="title || showCloseButton" class="modal-header">
          <h2 v-if="title" id="modal-title" class="modal-title">
            {{ title }}
          </h2>
          <button
            v-if="showCloseButton"
            type="button"
            class="btn-close btn-ghost"
            @click="handleCloseButtonClick"
            aria-label="Đóng modal"
          >
            <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true">
              <line x1="18" y1="6" x2="6" y2="18"></line>
              <line x1="6" y1="6" x2="18" y2="18"></line>
            </svg>
          </button>
        </header>

        <section class="modal-body">
          <slot />
        </section>

        <footer v-if="$slots.footer" class="modal-footer">
          <slot name="footer" />
        </footer>
      </div>
    </div>
  </Teleport>
</template>

<style scoped>
.modal-overlay {
  position: fixed;
  inset: 0;
  z-index: var(--z-modal);
  /* Không dùng backdrop-filter: nó tạo containing block khiến popup gốc của
     trình duyệt (<select>, <input type=date>) bị đặt sai toạ độ. */
  background: rgba(15, 23, 42, 0.68);
  display: flex;
  align-items: center;
  justify-content: center;
  padding: var(--space-4);
  animation: fadeIn var(--transition-fast) ease-out;
}

.modal-overlay[hidden] {
  display: none;
}

.modal-dialog {
  width: 100%;
  /* Căn giữa bằng flex của .modal-overlay (align-items/justify-content) — không
     dùng top/left + translate vì translate tạo containing block. */
  position: relative;
  max-height: 90vh;
  background: var(--color-surface-card);
  border-radius: var(--radius-xl);
  box-shadow: var(--shadow-lg);
  display: flex;
  flex-direction: column;
  overflow: hidden;
  animation: slideUp var(--transition-fast) ease-out;
}

.modal-header {
  padding: var(--space-4) var(--space-5);
  border-bottom: 1px solid var(--color-border);
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-3);
  flex-shrink: 0;
}

.modal-title {
  font-size: var(--fs-base);
  font-weight: 700;
  color: var(--color-text-primary);
  margin: 0;
}

.btn-close {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  padding: 0;
  border: none;
  background: transparent;
  color: var(--color-text-muted);
  border-radius: var(--radius-sm);
  cursor: pointer;
  transition: background-color var(--transition-fast), color var(--transition-fast);
}

.btn-close:hover {
  background: var(--color-surface-muted);
  color: var(--color-text-primary);
}

.btn-close:focus-visible {
  outline: var(--focus-ring);
  outline-offset: var(--focus-ring-offset);
}

.modal-body {
  padding: var(--space-5);
  overflow-y: auto;
  flex: 1;
  min-height: 0;
}

.modal-footer {
  padding: var(--space-3) var(--space-5);
  border-top: 1px solid var(--color-border);
  background: var(--color-bg-app);
  display: flex;
  flex-wrap: wrap;
  justify-content: flex-end;
  gap: var(--space-2);
  flex-shrink: 0;
}

@keyframes fadeIn {
  from {
    opacity: 0;
  }
  to {
    opacity: 1;
  }
}

/* Chỉ mờ dần: giữ hiệu ứng mà không tạo transform trên .modal-dialog. */
@keyframes slideUp {
  from {
    opacity: 0;
  }
  to {
    opacity: 1;
  }
}

@media (prefers-reduced-motion: reduce) {
  .modal-overlay,
  .modal-dialog {
    animation-duration: 0.01ms !important;
  }
}
</style>