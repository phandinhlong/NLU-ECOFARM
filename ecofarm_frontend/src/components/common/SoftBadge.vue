<script setup lang="ts">
import { computed } from 'vue'
import EfBadge from './EfBadge.vue'

const props = withDefaults(
  defineProps<{
    label: string
    variant?: 'success' | 'warning' | 'danger' | 'info' | 'muted' | 'brand' | 'teal' | 'purple' | 'neutral'
    dot?: boolean
    size?: 'sm' | 'default'
  }>(),
  { variant: 'muted', dot: true, size: 'default' },
)

const mappedVariant = computed(() => {
  switch (props.variant) {
    case 'success':
      return 'low'
    case 'warning':
      return 'med'
    case 'danger':
      return 'high'
    case 'info':
      return 'info'
    case 'brand':
      return 'teal'
    case 'muted':
      return 'neutral'
    default:
      return props.variant
  }
})
</script>

<template>
  <EfBadge
    :label="label"
    :variant="mappedVariant"
    :dot="dot"
    :size="size"
  />
</template>