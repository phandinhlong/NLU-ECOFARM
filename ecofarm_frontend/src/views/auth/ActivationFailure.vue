<script setup lang="ts">
import BrandHeader from '@/components/common/BrandHeader.vue'
</script>

<template>
  <main class="ef-gate">
    <div class="ef-gate__card">
      <BrandHeader title="Kích hoạt thất bại" subtitle="Hệ thống truy xuất nguồn gốc dưa lưới" />

      <div class="ef-gate__icon ef-gate__icon--bad">
        <FontAwesomeIcon icon="xmark" aria-hidden="true" />
      </div>

      <p class="ef-help text-center mb-4">
        Kích hoạt tài khoản thất bại. Token không hợp lệ hoặc đã hết hạn.
      </p>

      <BButton to="/login" variant="primary" class="w-100">Về trang đăng nhập</BButton>
      <p class="ef-gate__note">
        Cần hỗ trợ? <a href="#">Liên hệ quản trị viên</a>
      </p>
    </div>
  </main>
</template>
