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
            variant="danger"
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

  </div>
</template>

<style scoped>
.ef-farmer {
  /* Toàn app đặt `html, body { overflow: hidden }` cho app shell, nên khu vực
     công nhân phải tự làm vùng cuộn (giống LogLayout). Trước đây thiếu chỗ
     này: danh sách 20 lô cao 6204px trên màn 844px nhưng KHÔNG cuộn được —
     người dùng chỉ thấy 2 thẻ đầu, 18 thẻ còn lại không bao giờ tới được. */
  height: 100dvh;
  overflow-y: auto;
  overscroll-behavior: contain;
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
  /* 96px trước đây để chừa chỗ cho thanh điều hướng đáy; thanh này đã bỏ vì chỉ
     có một mục duy nhất, nên đệm đáy trở lại bình thường. */
  padding: 20px 16px 32px;
}

/* Trên thiết bị cảm ứng, liên kết trong thanh trên (thương hiệu, "Chi tiết lô")
   chỉ cao 20–33px — nhỏ hơn ngưỡng chạm 40px. Nới vùng chạm mà không đổi
   giao diện. */
@media (pointer: coarse) {
  .ef-farmer__bar a,
  .ef-farmer__bar button {
    min-height: 40px;
    display: inline-flex;
    align-items: center;
  }
}

@media (min-width: 992px) {
  .ef-farmer__bar,
  .ef-farmer__main {
    /* Rộng bằng khung ghi nhật ký (1100px) để hai khu vực không nhảy bề ngang
       khi công nhân chuyển qua lại. 960px trước đây để trống ~240px mỗi bên
       trên màn 1440px. */
    max-width: 1100px;
  }

  .ef-farmer__main {
    padding-bottom: 24px;
  }
}

/* Màn rộng: nới thêm để lưới 3 cột thẻ lô dùng hết chỗ thay vì bỏ trống
   ~185px mỗi bên. */
@media (min-width: 1400px) {
  .ef-farmer__bar,
  .ef-farmer__main {
    max-width: 1240px;
  }
}
</style>
