import { ref, type Ref } from 'vue'

export type ToastType = 'success' | 'error' | 'warning' | 'info'

export interface ToastAction {
  label: string
  onClick: (toast: Toast) => void
}

export interface Toast {
  id: string
  type: ToastType
  message: string
  duration?: number
  action?: ToastAction
  createdAt: number
}

export interface ToastOptions {
  duration?: number
  action?: ToastAction
}

const toasts = ref<Toast[]>([])
let toastId = 0

const generateId = () => `toast-${Date.now()}-${++toastId}`

const addToast = (type: ToastType, message: string, options: ToastOptions = {}) => {
  const id = generateId()
  const toast: Toast = {
    id,
    type,
    message,
    duration: options.duration ?? 4000,
    action: options.action,
    createdAt: Date.now(),
  }
  toasts.value.push(toast)
  return id
}

const dismiss = (id: string) => {
  const index = toasts.value.findIndex((t) => t.id === id)
  if (index !== -1) {
    toasts.value.splice(index, 1)
  }
}

const clear = () => {
  toasts.value = []
}

export const useToast = () => {
  const success = (message: string, options?: ToastOptions) => addToast('success', message, options)
  const error = (message: string, options?: ToastOptions) => addToast('error', message, options)
  const warning = (message: string, options?: ToastOptions) => addToast('warning', message, options)
  const info = (message: string, options?: ToastOptions) => addToast('info', message, options)

  return {
    toasts: toasts as Ref<Toast[]>,
    success,
    error,
    warning,
    info,
    dismiss,
    clear,
  }
}

export const toast = useToast()