<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import BrandHeader from '@/components/common/BrandHeader.vue'
import { useChangePasswordMutation } from '@/composables/useAuth'
import { authErrorMessage } from '@/utils/authError'
import type { ChangePasswordRequest } from '@/api/types/auth'

const route = useRoute()
const isValid = route.query.status === 'reset-password'

const form = reactive<ChangePasswordRequest>({ password: '', confirmPassword: '' })
const errors = reactive({ password: '', confirmPassword: '' })
const showPassword = ref(false)
const showConfirmPassword = ref(false)

const { mutate: changePassword, isPending, isError, error, reset } = useChangePasswordMutation()
const serverError = computed(() =>
  isError.value ? authErrorMessage(error.value, 'change-password') : '',
)

const passwordRegex = /^(?=.*[a-z])(?=.*[A-Z])(?=.*\d).{8,}$/

const validate = () => {
  errors.password = !form.password
      ? 'Vui lòng nhập mật khẩu'
      : !passwordRegex.test(form.password)
        ? 'Mật khẩu phải có ít nhất 8 ký tự, 1 chữ hoa, 1 chữ thường và 1 số'
        : ''
  errors.confirmPassword = !form.confirmPassword
      ? 'Vui lòng xác nhận mật khẩu'
      : form.confirmPassword !== form.password ? 'Mật khẩu xác nhận không khớp' : ''
  return !errors.password && !errors.confirmPassword
}

const submit = () => {
  if (!validate()) return
  changePassword(form)
}

watch(() => form.password, () => {
  errors.password = ''
  errors.confirmPassword = ''
})
watch(() => form.confirmPassword, () => { errors.confirmPassword = '' })

watch(form, () => {
  if (isError.value) reset()
})
</script>

<template>
  <main class="ef-gate">
    <div class="ef-gate__card">
      <template v-if="!isValid">
        <BrandHeader
          title="Đặt lại mật khẩu thất bại"
          subtitle="Hệ thống truy xuất nguồn gốc dưa lưới"
        />

        <div class="ef-gate__icon ef-gate__icon--bad">
          <FontAwesomeIcon icon="xmark" aria-hidden="true" />
        </div>

        <p class="ef-help text-center mb-4">
          Liên kết không hợp lệ hoặc đã hết hạn. Vui lòng yêu cầu lại liên kết đặt lại mật khẩu.
        </p>

        <BButton to="/login" variant="primary" class="w-100">Về trang đăng nhập</BButton>
        <p class="ef-gate__note">
          <RouterLink to="/forgot-password">Yêu cầu liên kết mới</RouterLink>
        </p>
      </template>

      <template v-else>
        <BrandHeader title="Đặt mật khẩu mới" subtitle="Nhập mật khẩu mới cho tài khoản của bạn" />

        <form class="ef-stack mt-4" novalidate @submit.prevent="submit">
          <p v-if="serverError" class="ef-error ef-server-error text-danger" role="alert">
            <FontAwesomeIcon icon="circle-exclamation" aria-hidden="true" />
            <span>{{ serverError }}</span>
          </p>

          <div>
            <label class="ef-label" for="newPassword">Mật khẩu</label>
            <div class="ef-input-eye">
              <BFormInput
                id="newPassword"
                v-model="form.password"
                name="password"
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
            <p v-if="errors.password" class="ef-error">{{ errors.password }}</p>
          </div>

          <div>
            <label class="ef-label" for="newConfirmPassword">Xác nhận mật khẩu</label>
            <div class="ef-input-eye">
              <BFormInput
                id="newConfirmPassword"
                v-model="form.confirmPassword"
                name="confirmPassword"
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
            <p v-if="errors.confirmPassword" class="ef-error">{{ errors.confirmPassword }}</p>
          </div>

          <BButton variant="primary" class="w-100" type="submit" :disabled="isPending">
            {{ isPending ? 'Đang lưu...' : 'Đặt lại mật khẩu' }}
          </BButton>
        </form>
      </template>
    </div>
  </main>
</template>
