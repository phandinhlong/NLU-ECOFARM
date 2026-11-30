<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { BButton } from 'bootstrap-vue-next'

const route = useRoute()
const router = useRouter()

interface BreadcrumbItem {
  label: string
  to?: string | object
  isCurrent?: boolean
}

type ButtonVariant = InstanceType<typeof BButton>['$props']['variant']

/** Ngày hiện tại, định dạng dd/mm/yyyy (không phụ thuộc locale trình duyệt). */
const today = computed(() => {
  const d = new Date()
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${pad(d.getDate())}/${pad(d.getMonth() + 1)}/${d.getFullYear()}`
})

const breadcrumbItems = computed<BreadcrumbItem[]>(() => {
  const meta = route.matched[route.matched.length - 1]?.meta
  const breadcrumb = (meta?.breadcrumb as string[] | undefined) ?? []
  const title = (meta?.title as string | undefined) ?? ''

  // Build trail from route hierarchy
  const items: BreadcrumbItem[] = [
    { label: 'Trang chủ', to: { name: 'dashboard' } }
  ]

  if (breadcrumb.length > 0) {
    breadcrumb.forEach((crumb, index) => {
      const isLast = index === breadcrumb.length - 1
      items.push({
        label: crumb,
        to: isLast ? undefined : undefined, // Parent routes would need explicit paths
        isCurrent: isLast
      })
    })
  } else if (title) {
    items.push({ label: title, isCurrent: true })
  }

  return items
})

// Quick actions for right side
const quickActions = computed(() => {
  const meta = route.matched[route.matched.length - 1]?.meta
  const actions = []

  // Chỉ thêm hành động khi route đích thực sự tồn tại: RouterLink tới
  // name không tồn tại sẽ throw "No match" và làm cả trang trắng.
  if (route.name === 'batches' && router.hasRoute('batch-create')) {
    actions.push({ label: 'Tạo lô mới', to: { name: 'batch-create' }, variant: 'primary' })
  }
  if (route.name === 'batch-activation' && router.hasRoute('print-labels')) {
    actions.push({ label: 'In tem', to: { name: 'print-labels' }, variant: 'outline' })
  }

  return actions
})
</script>

<template>
  <div class="ef-breadcrumbs-bar" role="navigation" aria-label="Đường dẫn">
    <div class="ef-breadcrumbs-bar__inner">
      <!-- Trail -->
      <nav class="ef-breadcrumbs-bar__trail" aria-label="Vị trí hiện tại">
        <ol class="ef-breadcrumb" role="list">
          <li v-for="(item, index) in breadcrumbItems" :key="`${item.label}-${index}`" class="ef-breadcrumb__item">
            <template v-if="index > 0">
              <span class="ef-breadcrumb__sep" aria-hidden="true">
                <FontAwesomeIcon icon="chevron-right" />
              </span>
            </template>
            <RouterLink
              v-if="item.to && !item.isCurrent"
              :to="item.to"
              class="ef-breadcrumb__link"
            >
              {{ item.label }}
            </RouterLink>
            <span
              v-else
              class="ef-breadcrumb__current"
              :aria-current="item.isCurrent ? 'page' : undefined"
            >
              {{ item.label }}
            </span>
          </li>
        </ol>
      </nav>

      <!-- Bên phải: ngày hôm nay + hành động nhanh của trang.
           Trước đây phần phải gần như luôn trống, tạo cảm giác dải trên cùng bị rỗng. -->
      <div class="ef-breadcrumbs-bar__meta">
        <FontAwesomeIcon icon="calendar-days" aria-hidden="true" />
        <span>Hôm nay, {{ today }}</span>
      </div>

      <!-- Quick Actions / State Simulation -->
      <div class="ef-breadcrumbs-bar__actions" v-if="quickActions.length > 0">
        <BButton
          v-for="action in quickActions"
          :key="action.label"
          :variant="(action.variant || 'outline') as ButtonVariant"
          size="sm"
          :to="action.to"
        >
          {{ action.label }}
        </BButton>
      </div>
    </div>
  </div>
</template>

<style scoped>
.ef-breadcrumbs-bar {
  position: sticky;
  top: var(--header-height);
  z-index: var(--z-sticky);
  background: var(--color-surface-card);
  border-bottom: 1px solid var(--color-border);
}

.ef-breadcrumbs-bar__inner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-4);
  max-width: var(--max-content-width);
  margin: 0 auto;
  padding: var(--space-3) var(--space-4);
}

.ef-breadcrumbs-bar__meta {
  display: inline-flex;
  align-items: center;
  gap: var(--space-2);
  flex-shrink: 0;
  padding: 4px 10px;
  border-radius: 999px;
  background: var(--color-surface-muted);
  border: 1px solid var(--color-border);
  font-size: var(--fs-xs);
  font-weight: 500;
  color: var(--color-text-secondary);
  font-variant-numeric: tabular-nums;
}

.ef-breadcrumbs-bar__trail {
  flex: 1 1 auto;
  min-width: 0;
  overflow-x: auto;
  -webkit-overflow-scrolling: touch;
}

.ef-breadcrumb {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--space-1);
  margin: 0;
  padding: 0;
  list-style: none;
  font-size: var(--fs-sm);
  white-space: nowrap;
}

.ef-breadcrumb__item {
  display: flex;
  align-items: center;
}

.ef-breadcrumb__sep {
  display: inline-flex;
  align-items: center;
  color: var(--color-text-muted);
  font-size: var(--fs-xs);
}

.ef-breadcrumb__link {
  color: var(--color-text-secondary);
  text-decoration: none;
  transition: color var(--transition-fast);
  padding: var(--space-1) 0;
}

.ef-breadcrumb__link:hover {
  color: var(--color-primary-teal);
  text-decoration: underline;
}

.ef-breadcrumb__current {
  font-weight: 600;
  color: var(--color-text-primary);
  padding: var(--space-1) 0;
}

.ef-breadcrumbs-bar__actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--space-2);
  flex-shrink: 0;
  margin-left: var(--space-4);
}

/* Mobile: smaller padding, single line */
@media (max-width: 767px) {
  .ef-breadcrumbs-bar__inner {
    padding: var(--space-3) var(--space-3);
  }

  .ef-breadcrumb {
    font-size: var(--fs-xs);
  }

  .ef-breadcrumbs-bar__actions {
    margin-left: var(--space-2);
  }
}

/* Tablet: full trail, 20px padding */
@media (min-width: 768px) and (max-width: 1199px) {
  .ef-breadcrumbs-bar__inner {
    padding: var(--space-3) var(--space-5);
  }
}

/* Desktop: 24px padding */
@media (min-width: 1200px) {
  /* Header (thanh trên) đã ẩn ở desktop nên dải breadcrumb phải bám mép trên.
     Trước đây vẫn sticky ở top: 64px → hở một băng trống 64px trên cùng. */
  .ef-breadcrumbs-bar {
    top: 0;
  }

  .ef-breadcrumbs-bar__inner {
    padding: var(--space-3) var(--space-6);
  }
}

/* Focus visible */
.ef-breadcrumb__link:focus-visible {
  outline: var(--focus-ring);
  outline-offset: var(--focus-ring-offset);
  border-radius: var(--radius-sm);
}

/* Reduced motion */
@media (prefers-reduced-motion: reduce) {
  .ef-breadcrumb__link {
    transition-duration: 0.01ms !important;
  }
}
</style>