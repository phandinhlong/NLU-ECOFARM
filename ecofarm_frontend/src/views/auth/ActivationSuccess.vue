<script setup lang="ts">
import BrandHeader from '@/components/common/BrandHeader.vue'
</script>

<template>
  <main class="ef-gate">
    <div class="ef-gate__card">
      <BrandHeader title="Kích hoạt thành công" subtitle="Hệ thống truy xuất nguồn gốc dưa lưới" />

      <div class="ef-gate__icon ef-gate__icon--ok">
        <FontAwesomeIcon icon="check" aria-hidden="true" />
      </div>

      <p class="ef-gate__lede">Kích hoạt tài khoản thành công!</p>

      <BButton to="/login" variant="primary" class="w-100">Đăng nhập ngay</BButton>
    </div>
  </main>
</template>
