<script setup lang="ts">
import { ref, watch, computed } from 'vue'
import Modal from './Modal.vue'

interface ConfirmModalProps {
  modelValue: boolean
  title: string
  message: string
  confirmText?: string
  cancelText?: string
  variant?: 'danger' | 'warning' | 'info'
  loading?: boolean
}

interface ConfirmModalEmits {
  (e: 'update:modelValue', value: boolean): void
  (e: 'confirm'): void
  (e: 'cancel'): void
}

const props = withDefaults(defineProps<ConfirmModalProps>(), {
  confirmText: 'Xác nhận',
  cancelText: 'Hủy',
  variant: 'danger',
  loading: false,
})

const emit = defineEmits<ConfirmModalEmits>()

const internalShow = ref(props.modelValue)

watch(
  () => props.modelValue,
  (val) => {
    internalShow.value = val
  }
)

const handleConfirm = () => {
  if (props.loading) return
  emit('confirm')
  internalShow.value = false
  emit('update:modelValue', false)
}

const handleCancel = () => {
  if (props.loading) return
  emit('cancel')
  internalShow.value = false
  emit('update:modelValue', false)
}

const confirmButtonClass = computed(() => {
  switch (props.variant) {
    case 'danger':
      return 'btn-danger'
    case 'warning':
      return 'btn-outline-warning'
    case 'info':
      return 'btn-primary'
    default:
      return 'btn-danger'
  }
})
</script>

<template>
  <Modal
    v-model="internalShow"
    :title="title"
    :closeOnBackdrop="!loading"
    :closeOnEscape="!loading"
    :showCloseButton="!loading"
    maxWidth="480px"
  >
    <div class="confirm-modal__message">
      {{ message }}
    </div>

    <template #footer>
      <button
        type="button"
        class="btn btn-ghost"
        @click="handleCancel"
        :disabled="loading"
      >
        {{ cancelText }}
      </button>
      <button
        type="button"
        :class="['btn', confirmButtonClass]"
        @click="handleConfirm"
        :disabled="loading"
      >
        <span v-if="loading" class="spinner-border spinner-border-sm" aria-hidden="true"></span>
        {{ confirmText }}
      </button>
    </template>
  </Modal>
</template>

<style scoped>
.confirm-modal__message {
  font-size: var(--fs-base);
  color: var(--color-text-secondary);
  line-height: 1.6;
  margin: 0;
}

.spinner-border {
  display: inline-block;
  width: 1rem;
  height: 1rem;
  vertical-align: -0.125em;
  border: 2px solid currentColor;
  border-right-color: transparent;
  border-radius: 50%;
  animation: spinner-border 0.75s linear infinite;
}

.spinner-border-sm {
  width: 0.875rem;
  height: 0.875rem;
  border-width: 1.5px;
}

@keyframes spinner-border {
  to {
    transform: rotate(360deg);
  }
}

@media (prefers-reduced-motion: reduce) {
  .spinner-border {
    animation-duration: 0.01ms !important;
  }
}
</style>