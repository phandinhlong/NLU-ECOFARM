<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/stores'

interface NavItem {
  name: string
  label: string
  icon: string
  roles?: string[]
  section: 'main' | 'catalog' | 'quality'
  badge?: number | string
}

const props = defineProps<{
  modelValue: boolean
}>()

const emit = defineEmits<{
  'update:modelValue': [value: boolean]
  close: []
}>()

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const userRoles = computed(() => userStore.user?.role ?? [])

const NAV_ITEMS: NavItem[] = [
  { name: 'dashboard', label: 'Tổng quan', icon: 'sliders', roles: ['ADMIN', 'ENGINEER'], section: 'main' },
  { name: 'batches', label: 'Quản lý lô dưa', icon: 'seedling', roles: ['ENGINEER', 'ADMIN', 'FARMER', 'USER'], section: 'main' },
  { name: 'greenhouses', label: 'Nhà màng', icon: 'warehouse', roles: ['ADMIN', 'ENGINEER', 'FARMER', 'USER'], section: 'catalog' },
  { name: 'varieties', label: 'Giống dưa', icon: 'leaf', roles: ['ADMIN', 'ENGINEER', 'FARMER', 'USER'], section: 'catalog' },
  { name: 'certificates', label: 'Chứng nhận', icon: 'shield-halved', roles: ['ADMIN', 'ENGINEER', 'FARMER', 'USER'], section: 'catalog' },
  { name: 'batch-activation', label: 'Kích hoạt lô & In tem', icon: 'box-open', roles: ['PACKER', 'ENGINEER', 'ADMIN', 'USER'], section: 'quality', badge: 3 },
  { name: 'exported-batches', label: 'Lô đã xuất', icon: 'file-export', roles: ['ADMIN', 'ENGINEER', 'PACKER', 'QUALITY_CONTROL'], section: 'quality' },
  { name: 'shipments', label: 'Phiếu xuất kho', icon: 'truck', roles: ['ADMIN', 'ENGINEER', 'PACKER', 'QUALITY_CONTROL'], section: 'quality' },
  { name: 'event-review', label: 'Duyệt nhật ký', icon: 'list-check', roles: ['ENGINEER', 'ADMIN'], section: 'quality' },
  { name: 'qc-harvest', label: 'Kiểm định & Thu hoạch', icon: 'clipboard-check', roles: ['ENGINEER', 'ADMIN', 'QUALITY_CONTROL'], section: 'quality' },
]

const canAccess = (roles?: string[]) =>
  !roles?.length || userRoles.value.some((r) => roles.includes(r))

const visibleItems = computed(() => NAV_ITEMS.filter((item) => canAccess(item.roles)))

const sections = computed(() => [
  { key: 'main', title: 'Vụ mùa', items: visibleItems.value.filter((i) => i.section === 'main') },
  { key: 'catalog', title: 'Danh mục', items: visibleItems.value.filter((i) => i.section === 'catalog') },
  { key: 'quality', title: 'Chất lượng & Truy xuất', items: visibleItems.value.filter((i) => i.section === 'quality') },
].filter((s) => s.items.length > 0))

const isActive = (name: string) => {
  if (route.name === name) return true
  if (name === 'batches' && (route.name === 'batch-detail' || route.name === 'batch-log')) return true
  if (name === 'batch-activation' && route.name === 'batch-activation-detail') return true
  if (name === 'qc-harvest' && route.name === 'batch-qc') return true
  return false
}

const closeSidebar = () => {
  emit('update:modelValue', false)
  emit('close')
}

const navigate = (name: string) => {
  router.push({ name })
  closeSidebar()
}
</script>

<template>
  <div class="ef-sidebar-wrapper">
    <!-- Backdrop (mobile) -->
    <div
      v-if="modelValue"
      class="ef-sidebar-backdrop"
      aria-hidden="true"
      @click="closeSidebar"
    />

    <!-- Sidebar -->
    <aside
      id="app-sidebar"
      class="ef-sidebar"
      :class="{ 'is-open': modelValue }"
      aria-label="Điều hướng chính"
      role="navigation"
    >
      <!-- Header -->
      <div class="ef-sidebar__header">
        <RouterLink to="{ name: 'dashboard' }" class="ef-brand" @click="closeSidebar">
          <span class="ef-brand__mark" aria-hidden="true">
            <img src="@/assets/logo.svg" alt="" width="32" height="28" />
          </span>
          <div class="ef-brand__text">
            <span class="ef-brand__title">EcoFarm</span>
            <span class="ef-brand__subtitle">Truy xuất nguồn gốc</span>
          </div>
        </RouterLink>

        <button
          type="button"
          class="ef-sidebar__close btn btn-icon btn-outline-secondary d-lg-none"
          aria-label="Đóng menu"
          @click="closeSidebar"
        >
          <FontAwesomeIcon icon="xmark" aria-hidden="true" />
        </button>
      </div>

      <!-- Navigation -->
      <nav class="ef-sidebar__nav" aria-label="Chức năng">
        <div v-for="section in sections" :key="section.key" class="ef-sidebar__section">
          <p class="ef-sidebar__section-title">{{ section.title }}</p>
          <ul class="ef-sidebar__list" role="list">
            <li v-for="item in section.items" :key="item.name" class="ef-sidebar__item">
              <RouterLink
                :to="{ name: item.name }"
                class="ef-sidebar__link"
                :class="{ 'is-active': isActive(item.name) }"
                :aria-current="isActive(item.name) ? 'page' : undefined"
                @click="navigate(item.name)"
              >
                <span class="ef-sidebar__icon" aria-hidden="true">
                  <FontAwesomeIcon :icon="item.icon" fixed-width />
                </span>
                <span class="ef-sidebar__label">{{ item.label }}</span>
                <span v-if="item.badge !== undefined" class="ef-sidebar__badge" :aria-label="`${item.badge} mục mới`">
                  {{ item.badge }}
                </span>
              </RouterLink>
            </li>
          </ul>
        </div>
      </nav>

      <!-- Footer -->
      <div class="ef-sidebar__footer">
        <RouterLink
          to="{ name: 'customer-trace' }"
          class="btn btn-outline-primary btn-sm ef-sidebar__public-link"
          @click="closeSidebar"
        >
          <FontAwesomeIcon icon="magnifying-glass" aria-hidden="true" />
          <span>Tra cứu công khai</span>
        </RouterLink>

        <div class="ef-sidebar__version">
          <span>Phiên bản 2.0.0</span>
          <a href="https://github.com/ecofarm" target="_blank" rel="noopener noreferrer" class="ef-sidebar__link-external">
            <FontAwesomeIcon icon="github" aria-hidden="true" />
            <span>GitHub</span>
          </a>
        </div>
      </div>
    </aside>
  </div>
</template>

<style scoped>
.ef-sidebar-wrapper {
  position: fixed;
  top: 0;
  left: 0;
  bottom: 0;
  z-index: var(--z-drawer);
  display: flex;
  pointer-events: none;
}

.ef-sidebar-backdrop {
  position: fixed;
  inset: 0;
  z-index: var(--z-backdrop);
  background: rgba(15, 23, 42, 0.6);
  backdrop-filter: blur(3px);
  opacity: 0;
  visibility: hidden;
  transition: opacity var(--transition-base), visibility var(--transition-base);
  pointer-events: auto;
}

.ef-sidebar-wrapper:has(.is-open) .ef-sidebar-backdrop {
  opacity: 1;
  visibility: visible;
}

.ef-sidebar {
  position: relative;
  z-index: 1;
  width: var(--sidebar-width);
  height: 100vh;
  height: 100dvh;
  background: var(--color-primary-navy);
  border-right: 1px solid var(--color-primary-navy-dark);
  display: flex;
  flex-direction: column;
  pointer-events: auto;
  transform: translateX(-100%);
  transition: transform var(--transition-base) cubic-bezier(0.4, 0, 0.2, 1);
}

@media (min-width: 1200px) {
  .ef-sidebar {
    position: sticky;
    top: 0;
    transform: none;
    z-index: var(--z-base);
    flex-shrink: 0;
  }

  .ef-sidebar-wrapper {
    position: static;
    height: auto;
  }
}

.ef-sidebar.is-open {
  transform: translateX(0);
}

.ef-sidebar__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-3);
  padding: var(--space-4);
  border-bottom: 1px solid var(--color-primary-navy-dark);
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

.ef-sidebar__close {
  flex-shrink: 0;
  width: 40px;
  height: 40px;
  color: var(--color-text-inverse);
  border-color: rgba(255, 255, 255, 0.2);
}

.ef-sidebar__close:hover {
  background: var(--color-primary-navy-light);
  border-color: rgba(255, 255, 255, 0.3);
  color: var(--color-text-inverse);
}

.ef-sidebar__nav {
  flex: 1 1 auto;
  overflow-y: auto;
  padding: var(--space-3) var(--space-2);
}

.ef-sidebar__section {
  margin-bottom: var(--space-4);
}

.ef-sidebar__section:last-child {
  margin-bottom: 0;
}

.ef-sidebar__section-title {
  margin: 0 0 var(--space-2) var(--space-2);
  font-size: var(--fs-2xs);
  font-weight: 700;
  letter-spacing: 0.08em;
  text-transform: uppercase;
  color: var(--color-accent-cyan);
}

.ef-sidebar__list {
  list-style: none;
  margin: 0;
  padding: 0;
}

.ef-sidebar__item {
  margin-bottom: 2px;
}

.ef-sidebar__link {
  display: flex;
  align-items: center;
  gap: var(--space-3);
  padding: var(--space-2) var(--space-3);
  border-radius: var(--radius-md);
  text-decoration: none;
  color: rgba(255, 255, 255, 0.8);
  font-size: var(--fs-sm);
  font-weight: 500;
  transition: background var(--transition-fast), color var(--transition-fast);
}

.ef-sidebar__link:hover {
  background: var(--color-primary-navy-light);
  color: var(--color-text-inverse);
}

.ef-sidebar__link.is-active {
  background: var(--color-primary-teal);
  color: var(--color-text-inverse);
  font-weight: 600;
}

.ef-sidebar__link.is-active::before {
  content: '';
  position: absolute;
  left: 0;
  top: 50%;
  transform: translateY(-50%);
  width: 3px;
  height: calc(100% - 8px);
  min-height: 24px;
  border-radius: 0 3px 3px 0;
  background: var(--color-accent-cyan);
}

.ef-sidebar__link.is-active .ef-sidebar__icon {
  background: rgba(255, 255, 255, 0.2);
}

.ef-sidebar__icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  border-radius: var(--radius-md);
  background: var(--color-primary-teal-soft);
  color: var(--color-primary-teal);
  font-size: var(--fs-base);
  flex-shrink: 0;
  transition: background var(--transition-fast), color var(--transition-fast);
}

.ef-sidebar__link.is-active .ef-sidebar__icon {
  background: rgba(255, 255, 255, 0.2);
  color: var(--color-text-inverse);
}

.ef-sidebar__label {
  flex: 1 1 auto;
  min-width: 0;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.ef-sidebar__badge {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 20px;
  height: 20px;
  padding: 0 6px;
  border-radius: var(--radius-full);
  background: var(--color-accent-cyan);
  color: var(--color-primary-navy);
  font-size: var(--fs-2xs);
  font-weight: 700;
  line-height: 1;
  flex-shrink: 0;
}

.ef-sidebar__link.is-active .ef-sidebar__badge {
  background: var(--color-text-inverse);
  color: var(--color-primary-teal);
}

.ef-sidebar__footer {
  padding: var(--space-4);
  border-top: 1px solid var(--color-primary-navy-dark);
  flex-shrink: 0;
}

.ef-sidebar__public-link {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: var(--space-2);
  width: 100%;
  margin-bottom: var(--space-3);
  color: var(--color-text-inverse);
  border-color: rgba(255, 255, 255, 0.3);
}

.ef-sidebar__public-link:hover {
  background: var(--color-primary-teal);
  border-color: var(--color-primary-teal);
  color: var(--color-text-inverse);
}

.ef-sidebar__version {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  font-size: var(--fs-2xs);
  color: rgba(255, 255, 255, 0.5);
  text-align: center;
}

.ef-sidebar__link-external {
  display: inline-flex;
  align-items: center;
  gap: var(--space-1);
  color: rgba(255, 255, 255, 0.6);
  text-decoration: none;
  transition: color var(--transition-fast);
}

.ef-sidebar__link-external:hover {
  color: var(--color-accent-cyan);
}

/* Focus visible */
.ef-sidebar__close:focus-visible,
.ef-sidebar__link:focus-visible,
.ef-sidebar__public-link:focus-visible,
.ef-sidebar__link-external:focus-visible {
  outline: var(--focus-ring);
  outline-offset: var(--focus-ring-offset);
}

/* Reduced motion */
@media (prefers-reduced-motion: reduce) {
  .ef-sidebar,
  .ef-sidebar-backdrop,
  .ef-sidebar__link,
  .ef-sidebar__icon,
  .ef-sidebar__close,
  .ef-sidebar__public-link,
  .ef-sidebar__link-external {
    transition-duration: 0.01ms !important;
  }
}

/* Scrollbar styling */
.ef-sidebar__nav::-webkit-scrollbar {
  width: 6px;
}

.ef-sidebar__nav::-webkit-scrollbar-track {
  background: transparent;
}

.ef-sidebar__nav::-webkit-scrollbar-thumb {
  background: rgba(255, 255, 255, 0.15);
  border-radius: 3px;
}

.ef-sidebar__nav::-webkit-scrollbar-thumb:hover {
  background: rgba(255, 255, 255, 0.3);
}
</style>