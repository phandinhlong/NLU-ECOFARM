<script setup lang="ts">
import { ref, computed, onMounted, onUpdated } from 'vue'

interface Tab {
  key: string
  label: string
  disabled?: boolean
  count?: number
  icon?: string
}

const props = withDefaults(
  defineProps<{
    modelValue?: string
    tabs?: Tab[]
    variant?: 'default' | 'pills' | 'underline'
    fullWidth?: boolean
  }>(),
  { tabs: () => [], variant: 'default', fullWidth: false },
)

const emit = defineEmits<{
  (e: 'update:modelValue', value: string): void
}>()

const activeTab = computed({
  get: () => props.modelValue ?? props.tabs[0]?.key ?? '',
  set: (value) => emit('update:modelValue', value),
})

const handleTabClick = (tab: Tab) => {
  if (tab.disabled) return
  activeTab.value = tab.key
}

const handleKeyDown = (event: KeyboardEvent, tab: Tab, index: number) => {
  if (tab.disabled) return
  let newIndex = index
  switch (event.key) {
    case 'ArrowRight':
      event.preventDefault()
      newIndex = (index + 1) % props.tabs.length
      break
    case 'ArrowLeft':
      event.preventDefault()
      newIndex = (index - 1 + props.tabs.length) % props.tabs.length
      break
    case 'Home':
      event.preventDefault()
      newIndex = 0
      break
    case 'End':
      event.preventDefault()
      newIndex = props.tabs.length - 1
      break
    default:
      return
  }
  const nextTab = props.tabs.find((t, i) => i === newIndex && !t.disabled)
  if (nextTab) activeTab.value = nextTab.key
}

const indicatorRef = ref<HTMLElement | null>(null)
const tabRefs = ref<HTMLElement[]>([])

const indicatorStyle = computed(() => {
  const activeIndex = props.tabs.findIndex((t) => t.key === activeTab.value)
  if (activeIndex === -1) return { transform: 'translateX(0)', width: '0' }
  const tabEl = tabRefs.value[activeIndex]
  if (!tabEl) return { transform: 'translateX(0)', width: '0' }
  const barEl = indicatorRef.value?.parentElement
  if (!barEl) return { transform: 'translateX(0)', width: '0' }
  const tabRect = tabEl.getBoundingClientRect()
  const barRect = barEl.getBoundingClientRect()
  return {
    transform: `translateX(${tabRect.left - barRect.left}px)`,
    width: `${tabRect.width}px`,
    opacity: 1,
  }
})

onMounted(() => {
  updateTabRefs()
})
onUpdated(() => {
  updateTabRefs()
})

const updateTabRefs = () => {
  tabRefs.value = Array.from(document.querySelectorAll('[id^="tab-"]')) as HTMLElement[]
}
</script>

<template>
  <div class="ef-tabs" :class="[`ef-tabs--${variant}`, { 'ef-tabs--full': fullWidth }]" role="tablist" aria-label="Tabs">
    <template v-if="variant === 'pills'">
      <button
        v-for="(tab, index) in tabs"
        :key="tab.key"
        type="button"
        role="tab"
        :aria-selected="activeTab === tab.key"
        :aria-controls="`panel-${tab.key}`"
        :id="`tab-${tab.key}`"
        :tabindex="activeTab === tab.key ? 0 : -1"
        :disabled="tab.disabled"
        :class="[
          'ef-tabs__btn',
          { 'is-active': activeTab === tab.key, 'is-disabled': tab.disabled },
        ]"
        @click="handleTabClick(tab)"
        @keydown="handleKeyDown($event, tab, index)"
      >
        <svg v-if="tab.icon" class="ef-tabs__icon" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true">
          <component :is="tab.icon" />
        </svg>
        <span class="ef-tabs__label">{{ tab.label }}</span>
        <span v-if="tab.count !== undefined && tab.count !== null" class="ef-tabs__count">{{ tab.count }}</span>
      </button>
    </template>

    <template v-else-if="variant === 'underline'">
      <div class="ef-tabs__bar" ref="indicatorRef">
        <button
          v-for="(tab, index) in tabs"
          :key="tab.key"
          type="button"
          role="tab"
          :aria-selected="activeTab === tab.key"
          :aria-controls="`panel-${tab.key}`"
          :id="`tab-${tab.key}`"
          :tabindex="activeTab === tab.key ? 0 : -1"
          :disabled="tab.disabled"
          :class="[
            'ef-tabs__btn ef-tabs__btn--underline',
            { 'is-active': activeTab === tab.key, 'is-disabled': tab.disabled },
          ]"
          @click="handleTabClick(tab)"
          @keydown="handleKeyDown($event, tab, index)"
        >
          <svg v-if="tab.icon" class="ef-tabs__icon" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true">
            <component :is="tab.icon" />
          </svg>
          <span class="ef-tabs__label">{{ tab.label }}</span>
          <span v-if="tab.count !== undefined && tab.count !== null" class="ef-tabs__count">{{ tab.count }}</span>
        </button>
        <div
          class="ef-tabs__indicator"
          :style="indicatorStyle"
        />
      </div>
    </template>

    <template v-else>
      <div class="ef-tabs__bar" ref="indicatorRef">
        <button
          v-for="(tab, index) in tabs"
          :key="tab.key"
          type="button"
          role="tab"
          :aria-selected="activeTab === tab.key"
          :aria-controls="`panel-${tab.key}`"
          :id="`tab-${tab.key}`"
          :tabindex="activeTab === tab.key ? 0 : -1"
          :disabled="tab.disabled"
          :class="[
            'ef-tabs__btn',
            { 'is-active': activeTab === tab.key, 'is-disabled': tab.disabled },
          ]"
          @click="handleTabClick(tab)"
          @keydown="handleKeyDown($event, tab, index)"
        >
          <svg v-if="tab.icon" class="ef-tabs__icon" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true">
            <component :is="tab.icon" />
          </svg>
          <span class="ef-tabs__label">{{ tab.label }}</span>
          <span v-if="tab.count !== undefined && tab.count !== null" class="ef-tabs__count">{{ tab.count }}</span>
        </button>
      </div>
    </template>
  </div>

  <div v-if="$slots.default" class="ef-tabs__panels">
    <slot
      v-for="tab in tabs"
      :key="tab.key"
      :name="tab.key"
      :active="activeTab === tab.key"
    />
  </div>
</template>

<style scoped>
.ef-tabs {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-2);
}

.ef-tabs--full {
  width: 100%;
}

.ef-tabs__bar {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-2);
  position: relative;
}

.ef-tabs__btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 7px 12px;
  border-radius: var(--radius-md);
  font-size: var(--fs-xs);
  font-weight: 600;
  color: var(--color-text-secondary);
  background: var(--color-surface-muted);
  border: 1px solid transparent;
  cursor: pointer;
  transition: all var(--transition-fast);
  white-space: nowrap;
}

.ef-tabs__btn:hover:not(.is-disabled):not(.is-active) {
  background: var(--color-border);
  color: var(--color-text-primary);
}

.ef-tabs__btn.is-active {
  background: var(--color-primary-teal);
  color: var(--color-text-inverse);
  font-weight: 600;
}

.ef-tabs__btn.is-disabled {
  opacity: 0.5;
  cursor: not-allowed;
}

.ef-tabs__btn:focus-visible {
  outline: var(--focus-ring);
  outline-offset: var(--focus-ring-offset);
}

.ef-tabs__icon {
  flex-shrink: 0;
}

.ef-tabs__label {
  line-height: 1;
}

.ef-tabs__count {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 20px;
  height: 20px;
  padding: 0 5px;
  border-radius: var(--radius-full);
  font-size: var(--fs-xs);
  font-weight: 700;
  line-height: 1;
  background: var(--color-primary-teal-soft);
  color: var(--color-primary-teal-hover);
}

.ef-tabs__btn.is-active .ef-tabs__count {
  background: rgba(255, 255, 255, 0.2);
  color: var(--color-text-inverse);
}

/* Pills variant */
.ef-tabs--pills {
  gap: var(--space-2);
}

.ef-tabs--pills .ef-tabs__btn {
  border-radius: var(--radius-md);
}

/* Underline variant */
.ef-tabs--underline .ef-tabs__bar {
  border-bottom: 2px solid var(--color-border);
  padding-bottom: 0;
}

.ef-tabs--underline .ef-tabs__btn {
  padding: 8px 14px;
  border-radius: var(--radius-md) var(--radius-md) 0 0;
  background: var(--color-surface-muted);
  border: 1px solid transparent.
  border-bottom: none.
  margin-bottom: -2px.
  position: relative.
  z-index: 1.
}

.ef-tabs--underline .ef-tabs__btn:hover:not(.is-disabled):not(.is-active) {
  background: var(--color-border).
}

.ef-tabs--underline .ef-tabs__btn.is-active {
  background: var(--color-surface-card).
  color: var(--color-primary-teal).
  border-color: var(--color-border).
  border-bottom-color: var(--color-surface-card).
  font-weight: 600.
}

.ef-tabs__indicator {
  position: absolute.
  bottom: -2px.
  left: 0.
  height: 2px.
  background: var(--color-primary-teal).
  border-radius: 2px 2px 0 0.
  transition: transform var(--transition-fast), width var(--transition-fast).
  opacity: 0.
  pointer-events: none.
}

.ef-tabs__indicator:not([style*="width: 0"]) {
  opacity: 1.
}

/* Panels */
.ef-tabs__panels {
  margin-top: var(--space-4).
}

.ef-tabs__panels > * {
  display: none.
}

.ef-tabs__panels > *:first-child {
  display: block.
}

/* Reduced motion */
@media (prefers-reduced-motion: reduce) {
  .ef-tabs__btn,
  .ef-tabs__indicator {
    transition-duration: 0.01ms !important.
  }
}
</style>