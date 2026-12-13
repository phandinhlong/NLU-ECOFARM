<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import BrandHeader from '@/components/common/BrandHeader.vue'
import { useRegisterMutation } from '@/composables/useAuth'
import { authErrorMessage } from '@/utils/authError'
import type { RegisterRequest } from '@/api/types/auth'

const emit = defineEmits<{ 'switch-to-login': [] }>()

const registerForm = reactive<RegisterRequest>({
  fullName: '',
  email: '',
  password: '',
  confirmPassword: ''
})
const registerErrors = reactive({ fullName: '', email: '', password: '', confirmPassword: '', role: '' })
const registerSuccess = ref(false)
const showPassword = ref(false)
const showConfirmPassword = ref(false)

const { mutate: register, isPending, isError, error, reset } = useRegisterMutation()

const serverError = computed(() =>
  isError.value ? authErrorMessage(error.value, 'register') : '',
)

const emailRegex = /^[^\s@]+@[^\s@]+\.[^\s@]+$/
const passwordRegex = /^(?=.*[a-z])(?=.*[A-Z])(?=.*\d).{8,}$/

const validate = () => {
  registerErrors.fullName = !registerForm.fullName ? 'Vui lòng nhập họ và tên' : ''
  registerErrors.email = !registerForm.email
      ? 'Vui lòng nhập email'
      : !emailRegex.test(registerForm.email) ? 'Email không hợp lệ' : ''
  registerErrors.password = !registerForm.password
      ? 'Vui lòng nhập mật khẩu'
      : !passwordRegex.test(registerForm.password)
        ? 'Mật khẩu phải có ít nhất 8 ký tự, 1 chữ hoa, 1 chữ thường và 1 số'
        : ''
  registerErrors.confirmPassword = !registerForm.confirmPassword
      ? 'Vui lòng xác nhận mật khẩu'
      : registerForm.confirmPassword !== registerForm.password ? 'Mật khẩu xác nhận không khớp' : ''
  return !registerErrors.fullName && !registerErrors.email && !registerErrors.password
      && !registerErrors.confirmPassword
}

const submit = () => {
  if (!validate()) return
  register(registerForm, { onSuccess: () => { registerSuccess.value = true } })
}

watch(() => registerForm.fullName, () => { registerErrors.fullName = '' })
watch(() => registerForm.email, () => { registerErrors.email = '' })
watch(() => registerForm.password, () => {
  registerErrors.password = ''
  registerErrors.confirmPassword = ''
})
watch(() => registerForm.confirmPassword, () => { registerErrors.confirmPassword = '' })

watch(registerForm, () => {
  if (isError.value) reset()
})
</script>

<template>
  <div v-if="registerSuccess" class="text-center">
    <div class="ef-gate__icon ef-gate__icon--ok mx-auto mb-3">
      <FontAwesomeIcon icon="check" aria-hidden="true" />
    </div>
    <h2 class="fs-5 fw-bold mt-3 mb-2">Đã gửi yêu cầu</h2>
    <p class="small text-body-secondary mb-4">
      Quản trị viên sẽ liên hệ với bạn qua email khi tài khoản được tạo.
    </p>
    <BButton variant="secondary" class="w-100 small" type="button" @click="emit('switch-to-login')">
      Quay lại đăng nhập
    </BButton>
  </div>

  <template v-else>
    <BrandHeader title="Đăng ký tài khoản" subtitle="Gửi yêu cầu để được quản trị viên cấp tài khoản" />

    <form class="d-flex flex-column gap-3 mt-4" novalidate @submit.prevent="submit">
      <p v-if="serverError" class="ef-error ef-server-error text-danger" role="alert">
        <FontAwesomeIcon icon="circle-exclamation" aria-hidden="true" />
        <span>{{ serverError }}</span>
      </p>

      <div>
        <label class="form-label" for="fullName">Họ và tên</label>
        <BFormInput
            id="fullName"
            v-model="registerForm.fullName"
            name="fullName"
            autocomplete="name"
            placeholder="Nguyễn Văn A"
            type="text"
            required
        />
        <p v-if="registerErrors.fullName" class="ef-error text-danger">{{ registerErrors.fullName }}</p>
      </div>

      <div>
        <label class="form-label" for="registerEmail">Email</label>
        <BFormInput
            id="registerEmail"
            v-model="registerForm.email"
            name="email"
            autocomplete="email"
            placeholder="nguyenvana@ecofarm.vn"
            type="email"
            required
        />
        <p v-if="registerErrors.email" class="ef-error text-danger">{{ registerErrors.email }}</p>
      </div>

      <div>
        <label class="form-label" for="registerPassword">Mật khẩu</label>
        <div class="ef-input-eye">
          <BFormInput
              id="registerPassword"
              v-model="registerForm.password"
              name="password"
              autocomplete="new-password"
              placeholder="Nhập mật khẩu"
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
        <p v-if="registerErrors.password" class="ef-error text-danger">{{ registerErrors.password }}</p>
      </div>

      <div>
        <label class="form-label" for="confirmPassword">Xác nhận mật khẩu</label>
        <div class="ef-input-eye">
          <BFormInput
              id="confirmPassword"
              v-model="registerForm.confirmPassword"
              name="confirmPassword"
              autocomplete="new-password"
              placeholder="Nhập lại mật khẩu"
              :type="showConfirmPassword ? 'text' : 'password'"
              required
          />
          <button
              class="ef-eye"
              type="button"
              aria-label="Hiện hoặc ẩn mật khẩu"
              @click="showConfirmPassword = !showConfirmPassword"
          >
            <FontAwesomeIcon
              :icon="showConfirmPassword ? 'eye-slash' : 'eye'"
              aria-hidden="true"
            />
          </button>
        </div>
        <p v-if="registerErrors.confirmPassword" class="ef-error text-danger">{{ registerErrors.confirmPassword }}</p>
      </div>

      <BButton variant="primary" class="w-100 mt-2" type="submit" :disabled="isPending">
        <FontAwesomeIcon v-if="isPending" icon="spinner" spin aria-hidden="true" />
        {{ isPending ? 'Đang gửi...' : 'Gửi yêu cầu' }}
      </BButton>

      <p class="ef-auth__note">
        Đã có tài khoản?
        <a href="#" @click.prevent="emit('switch-to-login')">Đăng nhập</a>
      </p>
    </form>
  </template>
</template>
