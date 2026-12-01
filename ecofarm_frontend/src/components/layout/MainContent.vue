<script setup lang="ts">
// MainContent is a pure wrapper component - no script logic needed
// All responsive behavior handled via CSS
</script>

<template>
  <main id="main-content" class="ef-main-content" role="main" tabindex="-1">
    <div class="ef-main-content__wrapper">
      <slot />
    </div>
  </main>
</template>

<style scoped>
.ef-main-content {
  flex: 1 1 auto;
  min-height: 0;
  /* Nhốt mọi phần tử absolute (ví dụ .visually-hidden) vào vùng cuộn này, để
     chúng không kéo dài <html> và sinh thanh cuộn trang thứ hai. */
  position: relative;
  overflow-y: auto;
  overscroll-behavior: contain;
  background: var(--color-bg-app);
}

.ef-main-content__wrapper {
  width: 100%;
  max-width: var(--max-content-width);
  margin: 0 auto;
  padding: var(--content-padding);
  min-height: calc(100vh - var(--header-height) - var(--breadcrumbs-height));
  /* Chừa 64px dưới cùng: thanh phân trang dính đáy không che dòng cuối của bảng. */
  padding-bottom: calc(var(--content-padding) + 64px) !important;
}

/* Desktop: header đã ẩn nên bớt khoảng trống trên cùng (24px → 16px). */
@media (min-width: 1200px) {
  .ef-main-content__wrapper {
    padding-top: var(--space-4);
  }
}

/* Mobile: 16px padding */
@media (max-width: 767px) {
  .ef-main-content__wrapper {
    padding: var(--space-4);
  }
}

/* Tablet: 20px padding */
@media (min-width: 768px) and (max-width: 1199px) {
  .ef-main-content__wrapper {
    padding: var(--space-5);
  }
}

/* Desktop: 24px padding */
@media (min-width: 1200px) {
  .ef-main-content__wrapper {
    padding: var(--space-6);
  }
}

/* Print styles - ensure content flows naturally */
@media print {
  .ef-main-content {
    overflow: visible;
    height: auto;
  }

  .ef-main-content__wrapper {
    max-width: none;
    padding: 0;
    min-height: auto;
  }
}
</style>