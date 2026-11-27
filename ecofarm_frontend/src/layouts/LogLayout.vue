<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import { useUserStore } from '@/stores'
import { useLogoutMutation } from '@/composables/useAuth'

const route = useRoute()
const userStore = useUserStore()
const { mutate: logout, isPending: isLoggingOut } = useLogoutMutation()

const displayName = computed(() => userStore.user?.fullName || userStore.user?.email || 'Người dùng')
const initials = computed(() =>
  displayName.value
    .split(' ')
    .filter(Boolean)
    .slice(-2)
    .map((part) => part.charAt(0).toUpperCase())
    .join(''),
)
const isFarmer = computed(() => {
  const roles = userStore.user?.role ?? []
  return roles.includes('FARMER') && !roles.includes('ENGINEER')
})
const detailTarget = computed(() =>
  isFarmer.value
    ? { name: 'farmer-batch-detail', params: { id: route.params.id } }
    : { name: 'batch-detail', params: { id: route.params.id } },
)
</script>

<template>
  <div class="ef-log">
    <header class="ef-log__top">
      <div class="ef-log__bar">
        <RouterLink :to="detailTarget" class="btn btn-sm btn-outline-secondary" aria-label="Quay lại">
          <FontAwesomeIcon icon="arrow-left" aria-hidden="true" />
        </RouterLink>

        <div class="lh-1 ms-1">
          <div class="fw-semibold">Ghi nhật ký canh tác</div>
          <div class="ef-brand-sub">EcoFarm</div>
        </div>

        <div class="ms-auto d-flex align-items-center gap-2">
          <span class="ef-avatar" :title="displayName" aria-hidden="true">{{ initials }}</span>
          <span class="ef-user d-none d-sm-flex">
            <span class="ef-user-name">{{ displayName }}</span>
            <span class="ef-user-role">{{ isFarmer ? 'Công nhân' : 'Kỹ sư' }}</span>
          </span>
          <BButton size="sm" variant="outline-secondary" :disabled="isLoggingOut" @click="logout()">
            Đăng xuất
          </BButton>
        </div>
      </div>
    </header>

    <main class="ef-log__main">
      <RouterView />
    </main>

    <nav class="ef-log__nav" aria-label="Điều hướng">
      <RouterLink
        :to="{ name: 'batch-log', params: { id: route.params.id } }"
        class="ef-log__nav-item"
      >
        <FontAwesomeIcon icon="clock-rotate-left" aria-hidden="true" />
        <span>Nhật ký</span>
      </RouterLink>
      <RouterLink :to="detailTarget" class="ef-log__nav-item">
        <FontAwesomeIcon icon="list-check" aria-hidden="true" />
        <span>Chi tiết lô</span>
      </RouterLink>
    </nav>
  </div>
</template>

<style scoped>
.ef-log {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  background: var(--ground);
}

.ef-log__top {
  position: sticky;
  top: 0;
  z-index: 20;
  background: var(--surface);
  border-bottom: 1px solid var(--line);
}

.ef-log__bar {
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
  max-width: 760px;
  margin: 0 auto;
  padding: 10px 16px;
}

.ef-log__main {
  flex: 1 1 auto;
  width: 100%;
  max-width: 760px;
  margin: 0 auto;
  padding: 20px 16px 96px;
}

.ef-log__nav {
  position: fixed;
  left: 0;
  right: 0;
  bottom: 0;
  z-index: 30;
  display: flex;
  background: var(--surface);
  border-top: 1px solid var(--line);
  padding-bottom: env(safe-area-inset-bottom, 0);
}

.ef-log__nav-item {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 3px;
  min-height: 54px;
  font-size: 0.6875rem;
  font-weight: 500;
  color: var(--ink-500);
  text-decoration: none;
}

.ef-log__nav-item svg {
  font-size: 0.9rem;
}

.ef-log__nav-item.router-link-active {
  color: var(--brand-700);
  font-weight: 600;
}

@media (min-width: 992px) {
  .ef-log__nav {
    position: static;
    max-width: 760px;
    margin: 0 auto 24px;
    border: 1px solid var(--line);
    border-radius: var(--r-md);
    overflow: hidden;
  }

  .ef-log__main {
    padding-bottom: 24px;
  }
}
</style>
