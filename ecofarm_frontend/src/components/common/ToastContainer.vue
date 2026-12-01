<script setup lang="ts">
import { computed, onBeforeUnmount, watch } from 'vue'
import type { Toast } from '@/composables/useToast'

interface ToastContainerProps {
  toasts: Toast[]
}

interface ToastContainerEmits {
  (e: 'remove', id: string): void
}

const props = defineProps<ToastContainerProps>()
const emit = defineEmits<ToastContainerEmits>()

/**
 * Hẹn giờ tự ẩn cho từng toast.
 *
 * Trước đây chỉ có thanh progress chạy hết rồi đứng im: toast "Đã duyệt sự kiện."
 * nằm lại mãi trên màn hình. Timer được dọn khi toast bị đóng tay hoặc component
 * bị huỷ để không gọi emit trên toast đã biến mất.
 */
const timers = new Map<string, ReturnType<typeof setTimeout>>()

const clearTimer = (id: string) => {
  const timer = timers.get(id)
  if (timer) {
    clearTimeout(timer)
    timers.delete(id)
  }
}

watch(
  () => props.toasts,
  (list) => {
    for (const item of list) {
      const duration = item.duration ?? 0
      if (duration <= 0 || timers.has(item.id)) continue
      timers.set(
        item.id,
        setTimeout(() => {
          timers.delete(item.id)
          emit('remove', item.id)
        }, duration),
      )
    }
    const alive = new Set(list.map((item) => item.id))
    for (const id of [...timers.keys()]) {
      if (!alive.has(id)) clearTimer(id)
    }
  },
  { deep: true, immediate: true },
)

onBeforeUnmount(() => {
  for (const id of [...timers.keys()]) clearTimer(id)
})

const accentColor = computed(() => (type: Toast['type']) => {
  switch (type) {
    case 'success':
      return 'var(--color-risk-low)'
    case 'error':
      return 'var(--color-risk-high)'
    case 'warning':
      return 'var(--color-risk-med)'
    case 'info':
    default:
      return 'var(--color-accent-cyan)'
  }
})

const handleClose = (id: string) => {
  emit('remove', id)
}

const handleKeyDown = (event: KeyboardEvent, id: string) => {
  if (event.key === 'Enter' || event.key === ' ') {
    event.preventDefault()
    handleClose(id)
  }
}
</script>

<template>
  <Teleport to="body">
    <div
      class="toast-container"
      role="region"
      aria-label="Thông báo"
      aria-live="polite"
      aria-atomic="true"
    >
      <div
        v-for="toast in toasts"
        :key="toast.id"
        class="toast"
        :class="[`toast--${toast.type}`]"
        :style="{
          borderLeftColor: accentColor(toast.type),
        }"
        role="alert"
        aria-live="polite"
        aria-atomic="true"
      >
        <div class="toast__icon" aria-hidden="true">
          <svg v-if="toast.type === 'success'" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
            <path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"></path>
            <polyline points="22 4 12 14.01 9 11.01"></polyline>
          </svg>
          <svg v-else-if="toast.type === 'error'" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
            <circle cx="12" cy="12" r="10"></circle>
            <line x1="15" y1="9" x2="9" y2="15"></line>
            <line x1="9" y1="9" x2="15" y2="15"></line>
          </svg>
          <svg v-else-if="toast.type === 'warning'" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
            <path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z"></path>
            <line x1="12" y1="9" x2="12" y2="13"></line>
            <line x1="12" y1="17" x2="12.01" y2="17"></line>
          </svg>
          <svg v-else width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
            <circle cx="12" cy="12" r="10"></circle>
            <line x1="12" y1="16" x2="12" y2="12"></line>
            <line x1="12" y1="8" x2="12.01" y2="8"></line>
          </svg>
        </div>

        <div class="toast__content">
          <p class="toast__message" v-html="toast.message" />
          <slot
            v-if="toast.action"
            name="action"
            :action="toast.action"
            :toast="toast"
          >
            <button
              v-if="toast.action"
              type="button"
              class="toast__action btn btn-ghost btn-sm"
              @click="toast.action.onClick?.(toast)"
            >
              {{ toast.action.label }}
            </button>
          </slot>
        </div>

        <button
          type="button"
          class="toast__close btn-ghost"
          @click="handleClose(toast.id)"
          @keydown="handleKeyDown($event, toast.id)"
          aria-label="Đóng thông báo"
        >
          <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true">
            <line x1="18" y1="6" x2="6" y2="18"></line>
            <line x1="6" y1="6" x2="18" y2="18"></line>
          </svg>
        </button>

        <div
          v-if="toast.duration && toast.duration > 0"
          class="toast__progress"
          :style="{
            '--progress-duration': `${toast.duration}ms`,
            backgroundColor: accentColor(toast.type),
          }"
          aria-hidden="true"
        />
      </div>
    </div>
  </Teleport>
</template>

<style scoped>
.toast-container {
  position: fixed;
  bottom: var(--space-4);
  right: var(--space-4);
  z-index: var(--z-toast);
  display: flex;
  flex-direction: column-reverse;
  gap: var(--space-2);
  max-width: 360px;
  width: 100%;
  pointer-events: none;
}

.toast {
  display: flex;
  align-items: flex-start;
  gap: var(--space-3);
  padding: var(--space-3) var(--space-4);
  background: var(--color-primary-navy);
  color: var(--color-text-inverse);
  border-radius: var(--radius-md);
  box-shadow: var(--shadow-lg);
  border-left: 4px solid var(--color-accent-cyan);
  pointer-events: auto;
  animation: slideIn var(--transition-fast) ease-out;
  position: relative;
  overflow: hidden;
}

.toast--success {
  border-left-color: var(--color-risk-low);
}

.toast--error {
  border-left-color: var(--color-risk-high);
}

.toast--warning {
  border-left-color: var(--color-risk-med);
}

.toast--info {
  border-left-color: var(--color-accent-cyan);
}

.toast__icon {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  width: 20px;
  height: 20px;
  color: currentColor;
}

.toast__content {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
}

.toast__message {
  margin: 0;
  font-size: var(--fs-sm);
  line-height: 1.5;
  color: inherit;
  word-wrap: break-word;
}

.toast__action {
  align-self: flex-start;
  color: var(--color-accent-cyan);
  font-weight: 600;
}

.toast__action:hover {
  background: rgba(255, 255, 255, 0.1);
  color: var(--color-text-inverse);
}

.toast__close {
  flex-shrink: 0;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  padding: 0;
  border: none;
  background: transparent;
  color: var(--color-text-muted);
  border-radius: var(--radius-sm);
  cursor: pointer;
  transition: background-color var(--transition-fast), color var(--transition-fast);
}

.toast__close:hover {
  background: rgba(255, 255, 255, 0.1);
  color: var(--color-text-inverse);
}

.toast__close:focus-visible {
  outline: var(--focus-ring);
  outline-offset: var(--focus-ring-offset);
}

.toast__progress {
  position: absolute;
  bottom: 0;
  left: 0;
  height: 3px;
  width: 100%;
  background: var(--color-accent-cyan);
  animation: progress var(--progress-duration) linear forwards;
  transform-origin: left;
}

@keyframes slideIn {
  from {
    opacity: 0;
    transform: translateX(100%) translateY(16px);
  }
  to {
    opacity: 1;
    transform: translateX(0) translateY(0);
  }
}

@keyframes progress {
  from {
    transform: scaleX(1);
  }
  to {
    transform: scaleX(0);
  }
}

@media (prefers-reduced-motion: reduce) {
  .toast,
  .toast__progress {
    animation-duration: 0.01ms !important;
  }
}

@media (max-width: 480px) {
  .toast-container {
    left: var(--space-3);
    right: var(--space-3);
    max-width: none;
    bottom: var(--space-3);
  }
}
</style>