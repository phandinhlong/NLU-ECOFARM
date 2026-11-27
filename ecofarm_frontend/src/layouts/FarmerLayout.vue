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
const detailTarget = computed(() =>
  route.params.id ? { name: 'farmer-batch-detail', params: { id: route.params.id } } : null,
)
</script>

<template>
  <div class="ef-farmer">
    <header class="ef-farmer__top">
      <div class="ef-farmer__bar">
        <RouterLink :to="{ name: 'farmer-home' }" class="ef-brand">
          <span class="ef-brand-icon" aria-hidden="true">
            <FontAwesomeIcon icon="leaf" />
          </span>
          <span class="lh-1">
            EcoFarm
            <span class="ef-brand-sub">Lô của tôi</span>
          </span>
        </RouterLink>

        <RouterLink
          v-if="detailTarget"
          :to="detailTarget"
          class="d-none d-md-inline small text-decoration-none ms-3"
        >
          Chi tiết lô
        </RouterLink>

        <div class="ms-auto d-flex align-items-center gap-2">
          <span class="ef-avatar" :title="displayName" aria-hidden="true">{{ initials }}</span>
          <span class="ef-user d-none d-sm-flex">
            <span class="ef-user-name">{{ displayName }}</span>
            <span class="ef-user-role">Công nhân</span>
          </span>
          <BButton
            size="sm"
            variant="outline-secondary"
            :disabled="isLoggingOut"
            title="Đăng xuất"
            aria-label="Đăng xuất"
            @click="logout()"
          >
            <FontAwesomeIcon icon="right-from-bracket" aria-hidden="true" />
          </BButton>
        </div>
      </div>
    </header>

    <main class="ef-farmer__main">
      <RouterView />
    </main>

    <nav class="ef-farmer__nav" aria-label="Điều hướng">
      <RouterLink :to="{ name: 'farmer-home' }" class="ef-farmer__nav-item">
        <FontAwesomeIcon icon="seedling" aria-hidden="true" />
        <span>Lô của tôi</span>
      </RouterLink>
    </nav>
  </div>
</template>

<style scoped>
.ef-farmer {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  background: var(--ground);
}

.ef-farmer__top {
  position: sticky;
  top: 0;
  z-index: 20;
  background: var(--surface);
  border-bottom: 1px solid var(--line);
}

.ef-farmer__bar {
  display: flex;
  align-items: center;
  gap: 12px;
  width: 100%;
  max-width: 720px;
  margin: 0 auto;
  padding: 10px 16px;
}

.ef-farmer__main {
  flex: 1 1 auto;
  width: 100%;
  max-width: 720px;
  margin: 0 auto;
  padding: 20px 16px 96px;
}

.ef-farmer__nav {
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

.ef-farmer__nav-item {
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

.ef-farmer__nav-item svg {
  font-size: 0.9rem;
}

.ef-farmer__nav-item.router-link-active {
  color: var(--brand-700);
  font-weight: 600;
}

@media (min-width: 992px) {
  .ef-farmer__bar,
  .ef-farmer__main {
    max-width: 960px;
  }

  /* Single destination: the top bar already identifies the section. */
  .ef-farmer__nav {
    display: none;
  }

  .ef-farmer__main {
    padding-bottom: 24px;
  }
}
</style>
