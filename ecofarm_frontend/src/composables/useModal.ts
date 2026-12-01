import { ref, type Ref, type Component, h } from 'vue'
import Modal from '@/components/common/Modal.vue'
import ConfirmModal from '@/components/common/ConfirmModal.vue'

interface ModalInstance {
  id: string
  component: Component
  props: Record<string, unknown>
  resolve: (value: unknown) => void
  reject: (reason?: unknown) => void
}

const modalStack = ref<ModalInstance[]>([])
let modalId = 0

const generateId = () => `modal-${Date.now()}-${++modalId}`

const openModal = <T = unknown>(
  component: Component,
  props: Record<string, unknown> = {}
): Promise<T> => {
  return new Promise((resolve, reject) => {
    const id = generateId()
    modalStack.value.push({
      id,
      component,
      props,
      resolve: resolve as (value: unknown) => void,
      reject,
    })
  })
}

const closeModal = (id: string, value?: unknown) => {
  const index = modalStack.value.findIndex((m) => m.id === id)
  if (index !== -1) {
    const modal = modalStack.value[index]
    if (modal) {
      modal.resolve(value)
      modalStack.value.splice(index, 1)
    }
  }
}

const closeAllModals = () => {
  modalStack.value.forEach((modal) => {
    modal.reject(new Error('Modal dismissed'))
  })
  modalStack.value = []
}

export interface ConfirmOptions {
  title: string
  message: string
  confirmText?: string
  cancelText?: string
  variant?: 'danger' | 'warning' | 'info'
}

const confirm = (options: ConfirmOptions): Promise<boolean> => {
  return new Promise((resolve) => {
    const id = generateId()

    const handleConfirm = () => {
      const index = modalStack.value.findIndex((m) => m.id === id)
      if (index !== -1) {
        const modal = modalStack.value[index]
        if (modal) {
          modal.resolve(true)
          modalStack.value.splice(index, 1)
        }
      }
    }

    const handleCancel = () => {
      const index = modalStack.value.findIndex((m) => m.id === id)
      if (index !== -1) {
        const modal = modalStack.value[index]
        if (modal) {
          modal.resolve(false)
          modalStack.value.splice(index, 1)
        }
      }
    }

    modalStack.value.push({
      id,
      component: ConfirmModal,
      props: {
        ...options,
        onConfirm: handleConfirm,
        onCancel: handleCancel,
      },
      resolve: () => {},
      reject: () => {},
    })
  })
}

export const useModal = () => {
  const modals = modalStack

  const open = <T = unknown>(component: Component, props?: Record<string, unknown>) =>
    openModal<T>(component, props)

  const close = (id: string, value?: unknown) => closeModal(id, value)

  const confirmModal = (options: ConfirmOptions) => confirm(options)

  return {
    modals: modals as Ref<ModalInstance[]>,
    open,
    close,
    confirm: confirmModal,
    closeAll: closeAllModals,
  }
}

export const modal = useModal()

export const ModalRenderer = () => {
  return modalStack.value.map((modalInstance) =>
    h(Modal, {
      key: modalInstance.id,
      modelValue: true,
      'onUpdate:modelValue': (value: boolean) => {
        if (!value) {
          const index = modalStack.value.findIndex((m) => m.id === modalInstance.id)
          if (index !== -1) {
            const modal = modalStack.value[index]
            if (modal) {
              modal.reject(new Error('Modal dismissed'))
              modalStack.value.splice(index, 1)
            }
          }
        }
      },
      ...modalInstance.props,
    }, {
      default: () => h(modalInstance.component, modalInstance.props),
      footer: modalInstance.props.footer,
    })
  )
}