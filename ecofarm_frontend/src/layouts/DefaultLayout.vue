<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref } from 'vue'
import TopHeader from '@/components/layout/TopHeader.vue'
import AppSidebar from '@/components/layout/AppSidebar.vue'
import BreadcrumbsBar from '@/components/layout/BreadcrumbsBar.vue'
import MainContent from '@/components/layout/MainContent.vue'
import ToastContainer from '@/components/common/ToastContainer.vue'
import { ModalRenderer } from '@/composables/useModal'
import { toast } from '@/composables/useToast'

const sidebarOpen = ref(false)

const toggleSidebar = () => {
  sidebarOpen.value = !sidebarOpen.value
}

const closeSidebar = () => {
  sidebarOpen.value = false
}

const handleToastRemove = (id: string) => {
  toast.dismiss(id)
}

/* Esc đóng menu: trên điện thoại drawer phủ gần hết màn hình, người dùng bàn
   phím (tablet có keyboard) cần một lối thoát nhanh ngoài nút ✕ và backdrop. */
const onKeydown = (event: KeyboardEvent) => {
  if (event.key === 'Escape' && sidebarOpen.value) closeSidebar()
}

onMounted(() => window.addEventListener('keydown', onKeydown))
onBeforeUnmount(() => window.removeEventListener('keydown', onKeydown))
</script>

<template>
  <div class="ef-shell">
    <!-- Skip Link -->
    <a href="#main-content" class="ef-skip-link">
      Chuyển đến nội dung chính
    </a>

    <!-- App Sidebar -->
    <AppSidebar
      :modelValue="sidebarOpen"
      @update:modelValue="sidebarOpen = $event"
      @close="closeSidebar"
    />

    <!-- Shell Content (Header + Main) -->
    <div class="ef-shell__content">
      <!-- Top Header -->
      <TopHeader @toggleMenu="toggleSidebar" />

      <!-- Breadcrumbs Bar -->
      <BreadcrumbsBar />

      <!-- Main Content -->
      <MainContent>
        <RouterView />
      </MainContent>
    </div>

    <!-- Toast Container (Global) -->
    <ToastContainer :toasts="toast.toasts.value" @remove="handleToastRemove" />

    <!-- Modal Renderer (Global) -->
    <ModalRenderer />
  </div>
</template>

<style scoped>
/* Shell: full viewport, only main content scrolls */
.ef-shell {
  display: flex;
  height: 100vh;
  height: 100dvh;
  overflow: hidden;
  background: var(--color-bg-app);
}

/* Shell content area: header + breadcrumbs + main */
.ef-shell__content {
  display: flex;
  flex-direction: column;
  flex: 1 1 auto;
  min-width: 0;
  min-height: 0;
  height: 100%;
  overflow: hidden;
}

/* Skip Link */
.ef-skip-link {
  position: absolute;
  top: -100%;
  left: var(--space-4);
  z-index: var(--z-toast);
  padding: var(--space-2) var(--space-3);
  background: var(--color-primary-navy);
  color: var(--color-text-inverse);
  font-size: var(--fs-sm);
  font-weight: 600;
  border-radius: var(--radius-md);
  text-decoration: none;
  transition: top var(--transition-fast);
}

.ef-skip-link:focus {
  top: var(--space-4);
  outline: var(--focus-ring);
  outline-offset: var(--focus-ring-offset);
}

/* Mobile: sidebar overlay, content full width */
@media (max-width: 1199px) {
  .ef-shell__content {
    width: 100%;
  }
}

/* Desktop: sidebar chiếm chỗ trong flex, content tự lấy phần còn lại.
   TRƯỚC ĐÂY khai báo thêm margin-left: var(--sidebar-width) nên content bị đẩy
   lệch đúng 260px (header bắt đầu ở x=520 thay vì 260) — bỏ. */
@media (min-width: 1200px) {
  .ef-shell {
    overflow: hidden;
  }

  .ef-shell__content {
    flex: 1 1 auto;
    min-width: 0;
  }
}

/* Auth mode: hide shell for login page */
.is-auth-mode .ef-shell {
  display: block;
}

.is-auth-mode .ef-shell__content {
  width: 100%;
  margin-left: 0;
}

@media (min-width: 1200px) {
  .is-auth-mode .ef-shell__content {
    width: 100%;
    margin-left: 0;
  }
}

/* Reduced motion */
@media (prefers-reduced-motion: reduce) {
  .ef-skip-link {
    transition-duration: 0.01ms !important;
  }
}
</style>