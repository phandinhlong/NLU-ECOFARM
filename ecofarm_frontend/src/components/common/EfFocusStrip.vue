<script setup lang="ts">
/**
 * Dải "điểm nhấn" đặt ngay dưới tiêu đề trang.
 *
 * Mục đích: người dùng mở trang ra là biết ngay (1) trang này đang có gì đáng chú ý
 * (con số lớn bên trái) và (2) bức tranh tổng thể ra sao (3 số phụ).
 * Không phải dashboard thu nhỏ — chỉ một dải cao ~80px để không chiếm chỗ của bảng.
 */
export interface FocusItem {
  label: string
  value: number | string
  tone?: 'ok' | 'warn' | 'danger' | 'muted'
}

const props = withDefaults(
  defineProps<{
    /** Nhãn của con số chính — phải là thứ người dùng cần thấy đầu tiên. */
    leadLabel: string
    leadValue: number | string
    /** Một câu nói người dùng nên làm gì / con số này nghĩa là gì. */
    leadHint?: string
    tone?: 'agri' | 'warn' | 'danger' | 'tech'
    items?: FocusItem[]
  }>(),
  { tone: 'agri', items: () => [] },
)

defineExpose({ props })
</script>

<template>
  <section class="ef-focus" :class="`ef-focus--${props.tone}`" :aria-label="`Điểm nhấn: ${props.leadLabel}`">
    <div class="ef-focus__lead">
      <span class="ef-focus__label">{{ props.leadLabel }}</span>
      <span class="ef-focus__value">{{ props.leadValue }}</span>
      <span v-if="props.leadHint" class="ef-focus__hint">{{ props.leadHint }}</span>
    </div>

    <ul v-if="props.items.length" class="ef-focus__items" role="list">
      <li v-for="item in props.items" :key="item.label" class="ef-focus__item">
        <span class="ef-focus__item-label">{{ item.label }}</span>
        <span class="ef-focus__item-value" :class="item.tone ? `is-${item.tone}` : undefined">
          {{ item.value }}
        </span>
      </li>
    </ul>
  </section>
</template>

<style scoped>
.ef-focus {
  display: flex;
  align-items: stretch;
  gap: var(--space-4);
  /* Màu nhấn dùng chung cho mọi con số trong dải: mỗi trang một sắc (nông vụ /
     cảnh báo / blockchain) thay vì để số thứ ba chìm màu chữ thường. */
  --focus-accent: var(--accent-bar, var(--color-primary-teal));
  padding: var(--space-4) var(--space-5);
  margin-bottom: var(--space-4);
  background: var(--bg-surface);
  border: 1px solid var(--color-border);
  border-left: 3px solid var(--accent-bar, var(--color-primary-teal));
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-sm);
}

.ef-focus--agri {
  --accent-bar: var(--color-primary-teal);
  --focus-tint: var(--color-primary-teal-soft);
}

.ef-focus--warn {
  --accent-bar: var(--color-risk-med);
  --focus-tint: var(--color-risk-med-bg);
}

.ef-focus--danger {
  --accent-bar: var(--color-risk-high);
  --focus-tint: var(--color-risk-high-bg);
}

.ef-focus--tech {
  --accent-bar: var(--tech-600);
  --focus-tint: var(--tech-soft);
}

.ef-focus__lead {
  display: flex;
  flex-direction: column;
  justify-content: center;
  gap: 2px;
  min-width: 190px;
  padding-right: var(--space-4);
  border-right: 1px solid var(--color-border);
}

.ef-focus__label {
  font-size: var(--fs-2xs);
  font-weight: 700;
  letter-spacing: 0.08em;
  text-transform: uppercase;
  color: var(--color-text-muted);
}

.ef-focus__value {
  font-size: 30px;
  font-weight: 700;
  line-height: 1.1;
  letter-spacing: -0.02em;
  font-variant-numeric: tabular-nums;
  color: var(--color-text-primary);
}

.ef-focus--warn .ef-focus__value {
  color: var(--color-risk-med-hover);
}

/* Dải "nông vụ": con số chính lấy màu nhấn của thương hiệu, không để đen như
   số liệu thường — đây là con số người dùng phải thấy đầu tiên. */
.ef-focus--agri .ef-focus__value {
  color: var(--color-primary-teal);
}

.ef-focus--danger .ef-focus__value {
  color: var(--color-risk-high-hover);
}

.ef-focus__hint {
  font-size: var(--fs-xs);
  color: var(--color-text-muted);
  text-wrap: pretty;
}

.ef-focus__items {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-2);
  margin: 0;
  padding: 0;
  list-style: none;
  flex: 1 1 auto;
}

/* Ô phụ giãn đều phần còn lại của dải: trước đây 2 ô dồn về trái, để lại
   một mảng trắng rất lớn bên phải (thấy rõ ở trang Giống dưa / Lô đã xuất). */
.ef-focus__item {
  display: flex;
  flex-direction: column;
  gap: 2px;
  flex: 1 1 0;
  padding: 0 var(--space-4);
  border-right: 1px solid var(--color-border);
}

.ef-focus__item:first-child {
  padding-left: var(--space-2);
}

.ef-focus__item:last-child {
  border-right: 0;
}

.ef-focus__item-label {
  font-size: var(--fs-xs);
  color: var(--color-text-muted);
  white-space: nowrap;
}

.ef-focus__item-value {
  font-size: var(--fs-md);
  font-weight: 700;
  font-variant-numeric: tabular-nums;
  color: var(--focus-accent, var(--color-primary-teal));
}

.ef-focus__item-value.is-ok {
  color: var(--color-risk-low-hover);
}

.ef-focus__item-value.is-warn {
  color: var(--color-risk-med-hover);
}

.ef-focus__item-value.is-danger {
  color: var(--color-risk-high-hover);
}

.ef-focus__item-value.is-muted {
  /* Con số "không có gì phải xử lý" vẫn phải đọc ra là số, không chìm hẳn vào nhãn. */
  color: var(--ink-700, var(--color-text-secondary));
}

@media (max-width: 991.98px) {
  .ef-focus {
    flex-wrap: wrap;
    gap: var(--space-3);
  }

  .ef-focus__lead {
    min-width: 100%;
    padding-right: 0;
    padding-bottom: var(--space-3);
    border-right: 0;
    border-bottom: 1px solid var(--color-border);
  }

  .ef-focus__items {
    flex-wrap: wrap;
  }

  .ef-focus__item {
    flex: 1 1 30%;
    padding: 0 var(--space-3) 0 0;
  }
}

@media (max-width: 575.98px) {
  .ef-focus {
    padding: var(--space-3) var(--space-4);
    margin-bottom: var(--space-3);
    gap: var(--space-2);
  }

  .ef-focus__value {
    font-size: 22px;
  }

  .ef-focus__hint {
    font-size: var(--fs-2xs);
    display: -webkit-box;
    -webkit-line-clamp: 2;
    line-clamp: 2;
    -webkit-box-orient: vertical;
    overflow: hidden;
  }

  .ef-focus__lead {
    padding-bottom: var(--space-2);
    gap: 0;
  }

  /* Lưới chia đều: trước đây flex 45% làm ô thứ ba rơi xuống hàng dưới (ô lẻ
     loi), còn flex 1 1 0 thì 4 ô bị bóp. Grid giữ các ô cùng bề rộng và cùng
     hàng, nhãn __ và số luôn thẳng hàng dọc giữa các ô. */
  .ef-focus__items {
    display: grid;
    grid-auto-flow: column;
    grid-auto-columns: minmax(0, 1fr);
    gap: 0 var(--space-2);
    align-items: start;
  }

  /* Ba ô phụ chia đều một hàng: trước đây 45% mỗi ô nên ô thứ ba rơi xuống
     hàng dưới, để lại một ô lẻ loi và một hàng trống. */
  .ef-focus__item {
    min-width: 0;
    padding: 0;
    border-right: 0;
  }

  /* Nhãn 2 dòng tối đa để các ô không so le nhau về chiều cao. */
  .ef-focus__item-label {
    display: -webkit-box;
    -webkit-line-clamp: 2;
    -webkit-box-orient: vertical;
    overflow: hidden;
    line-height: 1.25;
  }

  .ef-focus__item-label {
    font-size: var(--fs-2xs);
    white-space: normal;
  }

  .ef-focus__item-value {
    font-size: var(--fs-sm);
  }
}
</style>
