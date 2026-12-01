<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import Modal from '@/components/common/Modal.vue'
import SoftBadge from '@/components/common/SoftBadge.vue'
import { userService } from '@/api/services/user.service'
import { useToast } from '@/composables/useToast'
import { describeProblem } from '@/api/problem'
import {
  ASSIGNABLE_ROLES,
  ROLE_LABELS,
  sortRoles,
  type AdminUser,
} from '@/api/types/admin'

/**
 * Một cửa sổ cho cả ba việc: thêm người dùng, sửa hồ sơ/vai trò, và cấp lại mật
 * khẩu. Tách khỏi danh sách để trang danh sách không phình quá 500 dòng.
 */
const props = defineProps<{
  modelValue: boolean
  /** null = tạo mới. */
  user: AdminUser | null
}>()

const emit = defineEmits<{
  (e: 'update:modelValue', value: boolean): void
  (e: 'saved'): void
}>()

const toast = useToast()

/**
 * Bản sao của người dùng đang sửa. Sau mỗi thao tác (đổi quyền, khoá/mở,
 * đặt mật khẩu) danh sách sẽ tải lại, nhưng `props.user` là đối tượng cũ nên
 * nhãn trạng thái trong hộp thoại dễ sai. Giữ bản riêng và cập nhật từ phản hồi
 * của máy chủ để hộp thoại luôn nói đúng thực tế.
 */
const current = ref<AdminUser | null>(props.user)

const isOpen = computed({
  get: () => props.modelValue,
  set: (value: boolean) => emit('update:modelValue', value),
})

const isCreate = computed(() => !current.value)

const fullName = ref('')
const email = ref('')
const roles = ref<string[]>([])
const saving = ref(false)
const formError = ref('')

/** Khu vực đặt lại mật khẩu: chỉ mở khi bấm, tránh người dùng sửa nhầm. */
const passwordOpen = ref(false)
const newPassword = ref('')
const confirmPassword = ref('')
const passwordError = ref('')
const savingPassword = ref(false)

const statusBusy = ref(false)

const resetForm = () => {
  current.value = props.user
  const user = props.user
  fullName.value = user?.fullName ?? ''
  email.value = user?.email ?? ''
  roles.value = user ? sortRoles(user.roles).filter((r) => r !== 'USER') : ['FARMER']
  if (!roles.value.length) roles.value = ['FARMER']
  formError.value = ''
  passwordOpen.value = false
  newPassword.value = ''
  confirmPassword.value = ''
  passwordError.value = ''
}

watch(
  () => [props.modelValue, props.user?.id],
  () => {
    if (props.modelValue) resetForm()
  },
  { immediate: true },
)

const toggleRole = (role: string) => {
  if (roles.value.includes(role)) {
    roles.value = roles.value.filter((r) => r !== role)
  } else {
    roles.value = [...roles.value, role]
  }
}

const emailLooksValid = computed(() => /^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/.test(email.value.trim()))

const canSave = computed(() => {
  if (!fullName.value.trim() || !roles.value.length) return false
  if (isCreate.value) return emailLooksValid.value
  return true
})

const submit = async () => {
  if (!canSave.value || saving.value) return
  saving.value = true
  formError.value = ''
  try {
    if (isCreate.value) {
      await userService.adminCreate({
        fullName: fullName.value.trim(),
        email: email.value.trim(),
        roles: roles.value,
      })
      toast.success(
        'Đã tạo tài khoản. Hệ thống gửi email kích hoạt để người dùng tự đặt mật khẩu.',
      )
    } else if (current.value) {
      await userService.adminUpdateProfile(current.value.id, fullName.value.trim())
      const updated = await userService.adminUpdateRoles(current.value.id, roles.value)
      current.value = updated
      toast.success('Đã lưu thay đổi.')
    }
    emit('saved')
    isOpen.value = false
  } catch (error) {
    formError.value = describeProblem(error, 'Không lưu được. Vui lòng thử lại.')
  } finally {
    saving.value = false
  }
}

const submitPassword = async () => {
  if (!current.value || savingPassword.value) return
  passwordError.value = ''
  if (newPassword.value.length < 8) {
    passwordError.value = 'Mật khẩu phải có ít nhất 8 ký tự.'
    return
  }
  if (newPassword.value !== confirmPassword.value) {
    passwordError.value = 'Hai lần nhập mật khẩu không giống nhau.'
    return
  }
  savingPassword.value = true
  try {
    await userService.adminResetPassword(current.value.id, newPassword.value)
    // Máy chủ kích hoạt luôn tài khoản đang chờ khi đặt mật khẩu trực tiếp.
    current.value = { ...current.value, active: true }
    toast.success('Đã đặt mật khẩu mới. Hãy gửi mật khẩu này cho người dùng.')
    newPassword.value = ''
    confirmPassword.value = ''
    passwordOpen.value = false
    emit('saved')
  } catch (error) {
    passwordError.value = describeProblem(error, 'Không đặt được mật khẩu mới.')
  } finally {
    savingPassword.value = false
  }
}

const toggleStatus = async () => {
  if (!current.value || statusBusy.value) return
  statusBusy.value = true
  formError.value = ''
  try {
    const updated = await userService.adminUpdateStatus(current.value.id, !current.value.active)
    current.value = updated
    toast.success(updated.active ? 'Đã mở khoá tài khoản.' : 'Đã khoá tài khoản.')
    emit('saved')
  } catch (error) {
    formError.value = describeProblem(error, 'Không đổi được trạng thái tài khoản.')
  } finally {
    statusBusy.value = false
  }
}

const resendActivation = async () => {
  if (!current.value) return
  formError.value = ''
  try {
    await userService.adminResendActivation(current.value.id)
    toast.success('Đã gửi lại email kích hoạt.')
  } catch (error) {
    formError.value = describeProblem(error, 'Không gửi lại được email kích hoạt.')
  }
}
</script>

<template>
  <Modal
    v-model="isOpen"
    :title="isCreate ? 'Thêm người dùng' : 'Người dùng & quyền truy cập'"
    max-width="560px"
  >
    <div class="uf">
      <p v-if="isCreate" class="uf__hint">
        Người được thêm sẽ nhận email kích hoạt và tự đặt mật khẩu — quản trị viên
        không cần biết mật khẩu của họ.
      </p>

      <div v-else-if="current" class="uf__identity">
        <div class="uf__who">
          <span class="uf__name">{{ current.fullName || current.email }}</span>
          <span class="uf__email">{{ current.email }}</span>
        </div>
        <SoftBadge
          :variant="current.active ? 'success' : 'muted'"
          :label="current.active ? 'Đang hoạt động' : 'Không hoạt động'"
        />
      </div>

      <label class="uf__label" for="uf-fullname">Họ tên</label>
      <input id="uf-fullname" v-model="fullName" class="ef-input" maxlength="255" />

      <template v-if="isCreate">
        <label class="uf__label" for="uf-email">Email đăng nhập</label>
        <input
          id="uf-email"
          v-model="email"
          class="ef-input"
          type="email"
          autocomplete="off"
          placeholder="ten@ecofarm.com"
        />
        <p v-if="email && !emailLooksValid" class="uf__error">Email chưa đúng định dạng.</p>
      </template>

      <span class="uf__label">Vai trò</span>
      <div class="uf__roles">
        <button
          v-for="role in ASSIGNABLE_ROLES"
          :key="role"
          type="button"
          class="uf__role"
          :class="{ 'is-on': roles.includes(role) }"
          :aria-pressed="roles.includes(role)"
          @click="toggleRole(role)"
        >
          {{ ROLE_LABELS[role] }}
        </button>
      </div>
      <p v-if="!roles.length" class="uf__error">Chọn ít nhất một vai trò.</p>

      <p v-if="formError" class="uf__error">{{ formError }}</p>

      <div class="uf__actions">
        <button type="button" class="btn btn-outline-secondary" @click="isOpen = false">
          Huỷ
        </button>
        <button
          type="button"
          class="btn btn-primary"
          :disabled="!canSave || saving"
          @click="submit"
        >
          {{ saving ? 'Đang lưu…' : isCreate ? 'Tạo tài khoản' : 'Lưu thay đổi' }}
        </button>
      </div>

      <!-- Các thao tác chỉ có khi đang sửa một người dùng đã tồn tại. -->
      <section v-if="!isCreate && current" class="uf__panel">
        <h3 class="uf__panel-title">Mật khẩu</h3>
        <p v-if="!passwordOpen" class="uf__panel-text">
          Đặt mật khẩu mới trực tiếp khi người dùng không nhận được email.
        </p>

        <button
          v-if="!passwordOpen"
          type="button"
          class="btn btn-outline-secondary btn-sm"
          @click="passwordOpen = true"
        >
          Đặt lại mật khẩu
        </button>

        <template v-else>
          <label class="uf__label" for="uf-new-pass">Mật khẩu mới</label>
          <input
            id="uf-new-pass"
            v-model="newPassword"
            class="ef-input"
            type="text"
            autocomplete="new-password"
            placeholder="Ít nhất 8 ký tự"
          />
          <label class="uf__label" for="uf-confirm-pass">Nhập lại mật khẩu</label>
          <input
            id="uf-confirm-pass"
            v-model="confirmPassword"
            class="ef-input"
            type="text"
            autocomplete="new-password"
          />
          <p v-if="passwordError" class="uf__error">{{ passwordError }}</p>
          <div class="uf__actions">
            <button
              type="button"
              class="btn btn-outline-secondary"
              @click="passwordOpen = false"
            >
              Thôi
            </button>
            <button
              type="button"
              class="btn btn-primary"
              :disabled="savingPassword"
              @click="submitPassword"
            >
              {{ savingPassword ? 'Đang đặt…' : 'Đặt mật khẩu' }}
            </button>
          </div>
        </template>
      </section>

      <section v-if="!isCreate && current" class="uf__panel">
        <h3 class="uf__panel-title">Trạng thái tài khoản</h3>
        <p class="uf__panel-text">
          {{
            current.active
              ? 'Khoá tài khoản sẽ chặn đăng nhập ngay lập tức, dữ liệu đã ghi vẫn giữ nguyên.'
              : 'Tài khoản đang bị khoá: người dùng không đăng nhập được.'
          }}
        </p>
        <div class="uf__actions">
          <button
            v-if="!current.active"
            type="button"
            class="btn btn-outline-secondary btn-sm"
            @click="resendActivation"
          >
            Gửi lại email kích hoạt
          </button>
          <button
            type="button"
            class="btn btn-sm"
            :class="current.active ? 'btn-outline-danger' : 'btn-outline-success'"
            :disabled="statusBusy"
            @click="toggleStatus"
          >
            {{ current.active ? 'Khoá tài khoản' : 'Mở khoá tài khoản' }}
          </button>
        </div>
      </section>
    </div>
  </Modal>
</template>

<style scoped>
.uf {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.uf__hint,
.uf__panel-text {
  margin: 0 0 8px;
  font-size: var(--fs-sm);
  color: var(--ink-600);
}

.uf__identity {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 10px 12px;
  border: 1px solid var(--line);
  border-radius: var(--r-md);
  background: var(--surface-2, var(--surface));
  margin-bottom: 6px;
}

.uf__who {
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.uf__name {
  font-weight: 600;
  overflow-wrap: anywhere;
}

.uf__email {
  font-size: var(--fs-sm);
  color: var(--ink-600);
  overflow-wrap: anywhere;
}

.uf__label {
  margin-top: 10px;
  font-size: var(--fs-sm);
  font-weight: 600;
  color: var(--ink-700);
}

.uf__roles {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 6px;
}

.uf__role {
  min-height: 40px;
  padding: 8px 14px;
  border: 1px solid var(--line-strong);
  border-radius: 999px;
  background: var(--surface);
  color: var(--ink-700);
  font-size: var(--fs-sm);
}

.uf__role.is-on {
  border-color: var(--brand-500);
  background: var(--brand-050);
  color: var(--brand-800);
  font-weight: 600;
}

.uf__error {
  margin: 6px 0 0;
  font-size: var(--fs-sm);
  color: var(--bad-700, #b42318);
}

.uf__actions {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  justify-content: flex-end;
  margin-top: 14px;
}

.uf__actions .btn {
  min-height: 40px;
}

.uf__panel {
  margin-top: 18px;
  padding-top: 14px;
  border-top: 1px solid var(--line);
}

.uf__panel-title {
  margin: 0 0 4px;
  font-size: var(--fs-base);
  font-weight: 600;
}

@media (pointer: coarse) {
  .uf input.ef-input {
    font-size: 16px;
  }
}
</style>
