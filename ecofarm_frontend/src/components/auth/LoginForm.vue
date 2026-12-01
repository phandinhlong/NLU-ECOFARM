<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import BrandHeader from '@/components/common/BrandHeader.vue'
import { useLoginMutation } from '@/composables/useAuth'
import { authErrorMessage } from '@/utils/authError'
import type { LoginRequest } from '@/api/types/auth'

const emit = defineEmits<{ 'switch-to-register': [] }>()

const form = reactive<LoginRequest>({ email: '', password: '' })
const errors = reactive({ email: '', password: '' })
const showPassword = ref(false)

const { mutate: login, isPending, isError, error, reset } = useLoginMutation()

// Không bao giờ đổ nguyên chuỗi lỗi của backend (JDBC/500/stack trace) ra UI.
const serverError = computed(() =>
  isError.value ? authErrorMessage(error.value, 'login') : '',
)

const emailRegex = /^[^\s@]+@[^\s@]+\.[^\s@]+$/

const validate = () => {
  errors.email = !form.email
      ? 'Vui lòng nhập email'
      : !emailRegex.test(form.email) ? 'Email không hợp lệ' : ''
  if (!form.password) {
    errors.password = 'Vui lòng nhập mật khẩu'
  } else if (form.password.length < 8) {
    errors.password = 'Mật khẩu phải có ít nhất 8 ký tự'
  } else {
    errors.password = ''
  }
  return !errors.email && !errors.password
}

const submit = () => {
  if (!validate()) return
  login(form)
}

watch(() => form.email, () => { errors.email = '' })
watch(() => form.password, () => { errors.password = '' })

watch(form, () => {
  if (isError.value) reset()
})
</script>

<template>
  <BrandHeader title="Đăng nhập" subtitle="Hệ thống truy xuất nguồn gốc dưa lưới" />

  <form class="d-flex flex-column gap-3 mt-4" novalidate @submit.prevent="submit">
    <p v-if="serverError" class="ef-error ef-server-error text-danger" role="alert">
      <FontAwesomeIcon icon="circle-exclamation" aria-hidden="true" />
      <span>{{ serverError }}</span>
    </p>

    <div>
      <label class="form-label" for="email">Email</label>
      <BFormInput
          id="email"
          v-model="form.email"
          name="email"
          autocomplete="username"
          placeholder="Nhập email"
          type="text"
          required
      />
      <p v-if="errors.email" class="ef-error text-danger">{{ errors.email }}</p>
    </div>

    <div>
      <label class="form-label" for="password">Mật khẩu</label>
      <div class="ef-input-eye">
        <BFormInput
            id="password"
            v-model="form.password"
            name="password"
            autocomplete="current-password"
            placeholder="••••••••"
            :type="showPassword ? 'text' : 'password'"
            required
        />
        <button
            class="ef-eye"
            type="button"
            aria-label="Hiện hoặc ẩn mật khẩu"
            @click="showPassword = !showPassword"
        >
          <FontAwesomeIcon :icon="showPassword ? 'eye-slash' : 'eye'" aria-hidden="true" />
        </button>
      </div>
      <p v-if="errors.password" class="ef-error text-danger">{{ errors.password }}</p>
    </div>

    <div class="pt-1 text-end">
      <RouterLink to="/forgot-password" class="ef-link">Quên mật khẩu?</RouterLink>
    </div>

    <BButton variant="primary" class="w-100 mt-2" type="submit" :disabled="isPending">
      <FontAwesomeIcon v-if="isPending" icon="spinner" spin aria-hidden="true" />
      {{ isPending ? 'Đang đăng nhập...' : 'Đăng nhập' }}
    </BButton>

    <p class="ef-auth__note">
      Chưa có tài khoản?
      <a href="#" @click.prevent="emit('switch-to-register')">Đăng ký</a>
    </p>
    <p class="ef-auth__note">
      Cần hỗ trợ?
      <a href="#">Liên hệ quản trị viên</a>
    </p>
  </form>
</template>
