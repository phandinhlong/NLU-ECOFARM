<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import Sidebar from '@/components/Layout/Sidebar.vue'
import { useUserStore } from '@/stores'
import { useLogoutMutation } from '@/composables/useAuth'

const route = useRoute()
const userStore = useUserStore()
const { mutate: logout, isPending: isLoggingOut } = useLogoutMutation()

const mobileMenuOpen = ref(false)
const onKeyDown = (e: KeyboardEvent) => {
  if (e.key === 'Escape' && mobileMenuOpen.value) {
    mobileMenuOpen.value = false
  }
}
onMounted(() => window.addEventListener('keydown', onKeyDown))
onUnmounted(() => window.removeEventListener('keydown', onKeyDown))

const roles = computed(() => userStore.user?.role ?? [])
const ROLE_LABELS: Record<string, string> = {
  ADMIN: 'Quản trị viên',
  ENGINEER: 'Kỹ sư nông nghiệp',
  QUALITY_CONTROL: 'Kiểm định chất lượng',
  PACKER: 'Đóng gói',
  FARMER: 'Nông dân',
  USER: 'Người dùng',
}
const ROLE_PRIORITY = ['ADMIN', 'ENGINEER', 'QUALITY_CONTROL', 'PACKER', 'FARMER', 'USER']
const roleSummary = computed(() => {
  const primary = ROLE_PRIORITY.find((role) => roles.value.includes(role))
  return primary ? ROLE_LABELS[primary] : 'Người dùng'
})
const displayName = computed(() => userStore.user?.fullName || userStore.user?.email || 'Người dùng')
const initials = computed(() =>
  displayName.value
    .split(' ')
    .filter(Boolean)
    .slice(-2)
    .map((part) => part.charAt(0).toUpperCase())
    .join(''),
)
const currentLabel = computed(() => (route.meta.title as string | undefined) ?? 'Tổng quan')
</script>

<template>
  <div class="ef-shell">
    <Sidebar :mobile-open="mobileMenuOpen" @close="mobileMenuOpen = false" />

    <div class="ef-main">
      <header class="ef-topbar">
        <BButton
          size="sm"
          variant="outline-secondary"
          class="d-lg-none"
          aria-label="Mở menu điều hướng"
          @click="mobileMenuOpen = true"
        >
          <FontAwesomeIcon icon="bars" aria-hidden="true" />
        </BButton>

        <div class="ef-topbar__where">
          <span class="d-none d-sm-inline">EcoFarm</span>
          <span class="d-none d-sm-inline ef-topbar__sep" aria-hidden="true">/</span>
          <strong>{{ currentLabel }}</strong>
        </div>

        <div class="ef-topbar__right">
          <span class="ef-avatar" aria-hidden="true">{{ initials }}</span>
          <span class="ef-user d-none d-sm-flex">
            <span class="ef-user-name">{{ displayName }}</span>
            <span class="ef-user-role">{{ roleSummary }}</span>
          </span>
          <BButton
            size="sm"
            variant="outline-secondary"
            :disabled="isLoggingOut"
            @click="logout()"
          >
            Đăng xuất
          </BButton>
        </div>
      </header>

      <main class="ef-content">
        <div class="ef-page">
          <RouterView />
        </div>
      </main>
    </div>
  </div>
</template>
