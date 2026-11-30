<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { FontAwesomeIcon } from '@fortawesome/vue-fontawesome'

const props = defineProps<{
  /** Đang có điều kiện lọc: hiện nhãn "Đang lọc" và tự mở bảng lọc. */
  active?: boolean
}>()

const emit = defineEmits<{ (e: 'reset'): void }>()

/**
 * Dưới 1200px (điện thoại + tablet) bộ lọc thu gọn sau một nút để nội dung
 * không bị đẩy xuống nửa màn hình. Từ 1200px trở lên bảng lọc luôn mở như cũ.
 *
 * Nếu đang có điều kiện lọc thì mở sẵn: người dùng phải thấy vì sao danh sách
 * bị rút gọn, thay vì một danh sách ngắn không rõ nguyên nhân.
 */
const open = ref(false)
const active = computed(() => props.active ?? false)

watch(
  active,
  (isActive) => {
    if (isActive) open.value = true
  },
  { immediate: true },
)
</script>

<template>
  <div class="ef-filterpanel" :class="{ 'is-open': open }">
    <div class="ef-filterpanel__bar">
      <button
        type="button"
        class="ef-filterpanel__toggle"
        :aria-expanded="open"
        aria-controls="ef-filterpanel-body"
        @click="open = !open"
      >
        <FontAwesomeIcon icon="sliders" aria-hidden="true" />
        <span>Bộ lọc</span>
        <span v-if="active" class="ef-filterpanel__badge">Đang lọc</span>
        <FontAwesomeIcon
          :icon="open ? 'chevron-up' : 'chevron-down'"
          class="ef-filterpanel__caret"
          aria-hidden="true"
        />
      </button>

      <button
        v-if="active"
        type="button"
        class="ef-filterpanel__reset"
        @click="emit('reset')"
      >
        <FontAwesomeIcon icon="arrow-rotate-left" aria-hidden="true" />
        Xoá lọc
      </button>
    </div>

    <div id="ef-filterpanel-body" class="ef-filterpanel__body">
      <slot />
    </div>
  </div>
</template>

<style scoped>
.ef-filterpanel__bar {
  display: none;
}

.ef-filterpanel__toggle {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  min-height: 44px;
  padding: 0 14px;
  border: 1px solid var(--line-strong);
  border-radius: var(--radius-md);
  background: var(--surface);
  color: var(--ink-800);
  font-size: var(--fs-sm);
  font-weight: 600;
}

.ef-filterpanel__toggle[aria-expanded='true'] {
  border-color: var(--brand-600);
  background: var(--brand-100);
  color: var(--brand-800);
}

.ef-filterpanel__badge {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  height: 20px;
  padding: 0 8px;
  border-radius: 999px;
  background: var(--brand-600);
  color: #fff;
  font-size: var(--fs-2xs);
  font-weight: 700;
}

.ef-filterpanel__caret {
  margin-left: auto;
  font-size: 0.7rem;
  opacity: 0.7;
}

.ef-filterpanel__reset {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  min-height: 44px;
  padding: 0 12px;
  border: 1px solid var(--line);
  border-radius: var(--radius-md);
  background: var(--surface);
  color: var(--ink-600);
  font-size: var(--fs-sm);
}

/* Điện thoại, tablet (mọi thiết bị cảm ứng) và màn hẹp: gấp bộ lọc lại.
   `pointer: coarse` bắt cả iPad nằm ngang (1366px) — người dùng vẫn coi đó là
   tablet và không muốn thấy cả bảng lọc chiếm chỗ. */
@media (max-width: 1199.98px), (pointer: coarse) {
  .ef-filterpanel__bar {
    display: flex;
    align-items: center;
    gap: var(--space-2);
    margin-bottom: var(--space-3);
  }

  .ef-filterpanel__toggle {
    flex: 1 1 auto;
  }

  /* Mặc định gấp: nội dung trang hiện ra ngay dưới tiêu đề. */
  .ef-filterpanel__body {
    display: none;
  }

  .ef-filterpanel.is-open .ef-filterpanel__body {
    display: block;
  }
}
</style>
