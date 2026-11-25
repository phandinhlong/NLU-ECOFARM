<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import { useUserStore } from '@/stores'

interface NavItem {
  name: string
  label: string
  icon: string
  roles?: string[]
  section: 'main' | 'catalog' | 'quality'
}

const props = defineProps<{
  mobileOpen?: boolean
}>()

const emit = defineEmits<{
  close: []
}>()

const route = useRoute()
const userStore = useUserStore()

const userRoles = computed(() => userStore.user?.role ?? [])

const NAV_ITEMS: NavItem[] = [
  { name: 'dashboard', label: 'Tổng quan', icon: 'sliders', roles: ['ADMIN', 'ENGINEER'], section: 'main' },
  { name: 'batches', label: 'Quản lý lô dưa', icon: 'seedling', roles: ['ENGINEER', 'ADMIN', 'FARMER', 'USER'], section: 'main' },
  { name: 'greenhouses', label: 'Nhà màng', icon: 'warehouse', roles: ['ADMIN', 'ENGINEER', 'FARMER', 'USER'], section: 'catalog' },
  { name: 'varieties', label: 'Giống dưa', icon: 'leaf', roles: ['ADMIN', 'ENGINEER', 'FARMER', 'USER'], section: 'catalog' },
  { name: 'certificates', label: 'Chứng nhận VietGAP', icon: 'shield-halved', roles: ['ADMIN', 'ENGINEER', 'FARMER', 'USER'], section: 'catalog' },
  { name: 'batch-activation', label: 'Kích hoạt lô & In tem', icon: 'box-open', roles: ['PACKER', 'ENGINEER', 'ADMIN', 'USER'], section: 'quality' },
  { name: 'event-review', label: 'Duyệt nhật ký', icon: 'list-check', roles: ['ENGINEER', 'ADMIN'], section: 'quality' },
  { name: 'qc-harvest', label: 'Kiểm định & Thu hoạch', icon: 'clipboard-check', roles: ['ENGINEER', 'ADMIN', 'QUALITY_CONTROL'], section: 'quality' },
]

const canAccess = (roles?: string[]) =>
  !roles?.length || userRoles.value.some((r) => roles.includes(r))

const visibleItems = computed(() => NAV_ITEMS.filter((item) => canAccess(item.roles)))

const sections = computed(() => [
  { key: 'main', title: 'Quản lý vụ mùa', items: visibleItems.value.filter((i) => i.section === 'main') },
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
</script>

<template>
  <div>
    <!-- Backdrop for mobile drawer -->
    <div
      v-if="props.mobileOpen"
      class="ef-sidebar-backdrop d-lg-none position-fixed top-0 start-0 w-100 h-100 bg-dark bg-opacity-50"
      aria-hidden="true"
      @click="emit('close')"
    />

    <aside
      class="ef-sidebar d-flex flex-column bg-body border-end flex-shrink-0"
      :class="{ 'is-open': props.mobileOpen }"
      aria-label="Điều hướng chính"
    >
      <div class="ef-sidebar-header d-flex align-items-center justify-content-between px-3 border-bottom">
        <RouterLink
          :to="{ name: 'dashboard' }"
          class="d-flex align-items-center gap-2 text-decoration-none text-body fw-bold"
          @click="emit('close')"
        >
          <span class="ef-brand-icon d-flex align-items-center justify-content-center rounded-3 bg-primary-subtle text-primary">
            <FontAwesomeIcon icon="leaf" aria-hidden="true" />
          </span>
          <span>EcoFarm</span>
        </RouterLink>

        <BButton
          size="sm"
          variant="outline-secondary"
          class="d-lg-none"
          aria-label="Đóng menu"
          @click="emit('close')"
        >
          <FontAwesomeIcon icon="xmark" aria-hidden="true" />
        </BButton>
      </div>

      <nav class="flex-grow-1 overflow-y-auto p-3 d-flex flex-column gap-3">
        <div v-for="section in sections" :key="section.key">
          <p class="ef-nav-title text-uppercase text-body-secondary fw-bold mb-2 px-2">
            {{ section.title }}
          </p>
          <ul class="nav nav-pills flex-column gap-1">
            <li v-for="item in section.items" :key="item.name" class="nav-item">
              <RouterLink
                :to="{ name: item.name }"
                class="nav-link d-flex align-items-center gap-2 px-2 py-2 small fw-medium"
                :class="isActive(item.name) ? 'active' : 'text-body'"
                @click="emit('close')"
              >
                <FontAwesomeIcon :icon="item.icon" fixed-width aria-hidden="true" />
                <span>{{ item.label }}</span>
              </RouterLink>
            </li>
          </ul>
        </div>
      </nav>

      <div class="p-3 border-top">
        <RouterLink
          :to="{ name: 'customer-trace' }"
          class="btn btn-outline-primary btn-sm w-100 d-flex align-items-center justify-content-center gap-2"
          @click="emit('close')"
        >
          <FontAwesomeIcon icon="magnifying-glass" aria-hidden="true" />
          <span>Tra cứu công khai</span>
        </RouterLink>
      </div>
    </aside>
  </div>
</template>

<style scoped>
.ef-sidebar {
  width: 260px;
  height: 100%;
  background-color: var(--bs-body-bg);
}

.ef-sidebar-header {
  min-height: 64px;
  border-bottom: 1px solid var(--border-light);
}

.ef-brand-icon {
  width: 36px;
  height: 36px;
  font-size: 1.05rem;
}

.ef-nav-title {
  font-size: 0.68rem;
  letter-spacing: 0.08em;
  color: var(--text-light);
}

.ef-sidebar-backdrop {
  z-index: 1040;
}

@media (max-width: 991.98px) {
  .ef-sidebar {
    position: fixed;
    top: 0;
    left: 0;
    bottom: 0;
    z-index: 1045;
    transform: translateX(-100%);
    transition: transform 0.2s ease-in-out;
  }

  .ef-sidebar.is-open {
    transform: translateX(0);
    box-shadow: 0 0.5rem 1.5rem rgba(0, 0, 0, 0.2);
  }
}
</style>
