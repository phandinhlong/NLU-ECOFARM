<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/stores'
import { useLogoutMutation } from '@/composables/useAuth'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const { mutate: logout, isPending: isLoggingOut } = useLogoutMutation()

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

const mobileMenuOpen = ref(false)

defineEmits<{
  toggleMenu: []
}>()

const toggleMenu = () => {
  mobileMenuOpen.value = !mobileMenuOpen.value
  // Emit to parent for drawer control
}

const handleLogout = () => {
  logout()
}
</script>

<template>
  <header class="ef-header" role="banner">
    <div class="ef-header__inner">
      <!-- Hamburger (mobile) -->
      <button
        type="button"
        class="ef-header__hamburger btn btn-icon btn-outline-secondary d-lg-none"
        aria-label="Mở menu điều hướng"
        aria-expanded="false"
        aria-controls="app-sidebar"
        @click="$emit('toggleMenu')"
      >
        <FontAwesomeIcon icon="bars" aria-hidden="true" />
      </button>

      <!-- Brand -->
      <div class="ef-header__brand">
        <RouterLink to="{ name: 'dashboard' }" class="ef-brand" aria-label="EcoFarm - Trang chủ">
          <span class="ef-brand__mark" aria-hidden="true">
            <img src="@/assets/logo.svg" alt="" width="32" height="28" />
          </span>
          <div class="ef-brand__text">
            <span class="ef-brand__title">EcoFarm</span>
            <span class="ef-brand__subtitle">Truy xuất nguồn gốc</span>
          </div>
        </RouterLink>
      </div>

      <!-- Search (desktop only) -->
      <div class="ef-header__search d-none d-lg-flex">
        <label for="header-search" class="visually-hidden">Tìm kiếm</label>
        <div class="ef-search">
          <FontAwesomeIcon icon="magnifying-glass" class="ef-search__icon" aria-hidden="true" />
          <input
            id="header-search"
            type="search"
            class="form-control ef-search__input"
            placeholder="Tìm lô, nhà màng, chứng nhận..."
            aria-describedby="search-hint"
          />
          <span id="search-hint" class="visually-hidden">Nhập từ khóa để tìm kiếm lô dưa, nhà màng, chứng nhận</span>
        </div>
      </div>

      <!-- Actions (right side) -->
      <div class="ef-header__actions">
        <!-- Language Switcher (desktop) -->
        <div class="ef-header__lang d-none d-md-flex">
          <label for="lang-select" class="visually-hidden">Ngôn ngữ</label>
          <select
            id="lang-select"
            class="form-select form-select-sm ef-lang-select"
            aria-label="Chọn ngôn ngữ"
          >
            <option value="vi">🇻🇳 Tiếng Việt</option>
            <option value="en">🇺🇸 English</option>
          </select>
        </div>

        <!-- Notifications -->
        <button
          type="button"
          class="btn btn-icon btn-ghost ef-header__noti"
          aria-label="Thông báo"
          aria-haspopup="true"
        >
          <FontAwesomeIcon icon="bell" aria-hidden="true" />
          <span class="ef-header__badge" aria-label="3 thông báo chưa đọc">3</span>
        </button>

        <!-- User Chip -->
        <div class="ef-header__user d-none d-md-flex">
          <RouterLink :to="{ name: 'profile' }" class="ef-user-chip" aria-label="Hồ sơ người dùng">
            <span class="ef-avatar" aria-hidden="true">{{ initials }}</span>
            <div class="ef-user-chip__info">
              <span class="ef-user-chip__name">{{ displayName }}</span>
              <span class="ef-user-chip__role">{{ roleSummary }}</span>
            </div>
          </RouterLink>
        </div>

        <!-- Mobile user chip (avatar only) -->
        <div class="ef-header__user-mobile d-md-none">
          <button type="button" class="btn btn-icon btn-ghost ef-avatar-btn" aria-label="Menu người dùng" aria-haspopup="true">
            <span class="ef-avatar ef-avatar--sm">{{ initials }}</span>
          </button>
        </div>
      </div>
    </div>
  </header>
</template>

<style scoped>
.ef-header {
  position: sticky;
  top: 0;
  z-index: var(--z-header);
  height: var(--header-height);
  background: var(--color-primary-navy);
  border-bottom: 1px solid var(--color-primary-navy-dark);
}

.ef-header__inner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-4);
  height: 100%;
  max-width: calc(var(--max-content-width) + var(--sidebar-width));
  margin: 0 auto;
  padding: 0 var(--space-4);
}

.ef-header__hamburger {
  flex-shrink: 0;
  width: 40px;
  height: 40px;
  color: var(--color-text-inverse);
  border-color: rgba(255, 255, 255, 0.2);
}

.ef-header__hamburger:hover {
  background: var(--color-primary-navy-light);
  border-color: rgba(255, 255, 255, 0.3);
  color: var(--color-text-inverse);
}

.ef-header__brand {
  flex-shrink: 0;
}

.ef-brand {
  display: flex;
  align-items: center;
  gap: var(--space-3);
  text-decoration: none;
  color: var(--color-text-inverse);
}

.ef-brand__mark {
  flex-shrink: 0;
}

.ef-brand__text {
  display: flex;
  flex-direction: column;
  line-height: 1.1;
}

.ef-brand__title {
  font-size: var(--fs-lg);
  font-weight: 700;
  letter-spacing: -0.02em;
  color: var(--color-text-inverse);
}

.ef-brand__subtitle {
  font-size: var(--fs-xs);
  font-weight: 500;
  color: var(--color-accent-cyan);
  letter-spacing: 0.02em;
  text-transform: uppercase;
}

.ef-header__search {
  flex: 1 1 auto;
  max-width: 480px;
  min-width: 280px;
}

.ef-search {
  position: relative;
  width: 100%;
}

.ef-search__icon {
  position: absolute;
  left: var(--space-3);
  top: 50%;
  transform: translateY(-50%);
  color: var(--color-text-muted);
  font-size: var(--fs-base);
  pointer-events: none;
}

.ef-search__input {
  width: 100%;
  padding-left: 40px;
  background: var(--color-primary-navy-light);
  border: 1px solid rgba(255, 255, 255, 0.15);
  color: var(--color-text-inverse);
}

.ef-search__input::placeholder {
  color: rgba(255, 255, 255, 0.5);
}

.ef-search__input:hover {
  border-color: rgba(255, 255, 255, 0.3);
  background: var(--color-primary-navy-light);
}

.ef-search__input:focus {
  border-color: var(--color-accent-cyan);
  box-shadow: 0 0 0 3px rgba(76, 224, 210, 0.15);
  background: var(--color-primary-navy-light);
  color: var(--color-text-inverse);
}

.ef-header__actions {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  flex-shrink: 0;
}

.ef-header__lang {
  margin-right: var(--space-2);
}

.ef-lang-select {
  width: auto;
  min-width: 140px;
  padding: 4px 32px 4px 10px;
  font-size: var(--fs-xs);
  background: var(--color-primary-navy-light);
  border: 1px solid rgba(255, 255, 255, 0.15);
  color: var(--color-text-inverse);
}

.ef-lang-select:focus {
  border-color: var(--color-accent-cyan);
  box-shadow: 0 0 0 3px rgba(76, 224, 210, 0.15);
}

.ef-header__noti {
  position: relative;
  width: 40px;
  height: 40px;
  color: var(--color-text-inverse);
}

.ef-header__noti:hover {
  background: var(--color-primary-navy-light);
  color: var(--color-text-inverse);
}

.ef-header__badge {
  position: absolute;
  top: 4px;
  right: 4px;
  min-width: 16px;
  height: 16px;
  padding: 0 4px;
  border-radius: var(--radius-full);
  background: var(--color-risk-high);
  color: #fff;
  font-size: 10px;
  font-weight: 700;
  line-height: 16px;
  text-align: center;
}

.ef-header__user {
  margin-left: var(--space-2);
}

.ef-user-chip {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  padding: var(--space-1) var(--space-2) var(--space-1) var(--space-1);
  border-radius: var(--radius-full);
  text-decoration: none;
  color: var(--color-text-inverse);
  background: rgba(255, 255, 255, 0.08);
  transition: background var(--transition-fast);
}

.ef-user-chip:hover {
  background: rgba(255, 255, 255, 0.15);
  color: var(--color-text-inverse);
}

.ef-user-chip__info {
  display: flex;
  flex-direction: column;
  line-height: 1.2;
}

.ef-user-chip__name {
  font-size: var(--fs-sm);
  font-weight: 600;
  color: var(--color-text-inverse);
}

.ef-user-chip__role {
  font-size: var(--fs-xs);
  font-weight: 500;
  color: var(--color-accent-cyan);
  text-transform: uppercase;
  letter-spacing: 0.02em;
}

.ef-header__user-mobile {
  flex-shrink: 0;
}

.ef-avatar-btn {
  width: 40px;
  height: 40px;
  padding: 0;
}

.ef-avatar {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  border-radius: var(--radius-full);
  background: var(--color-primary-teal);
  color: var(--color-text-inverse);
  font-size: var(--fs-sm);
  font-weight: 700;
  line-height: 1;
}

.ef-avatar--sm {
  width: 32px;
  height: 32px;
  font-size: var(--fs-xs);
}

/* Focus visible */
.ef-header__hamburger:focus-visible,
.ef-lang-select:focus-visible,
.ef-header__noti:focus-visible,
.ef-user-chip:focus-visible,
.ef-avatar-btn:focus-visible,
.ef-search__input:focus-visible {
  outline: var(--focus-ring);
  outline-offset: var(--focus-ring-offset);
}

/* Reduced motion */
@media (prefers-reduced-motion: reduce) {
  .ef-brand,
  .ef-search__input,
  .ef-user-chip,
  .ef-header__noti,
  .ef-lang-select {
    transition-duration: 0.01ms !important;
  }
}
</style>