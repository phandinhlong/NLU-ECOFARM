<script setup lang="ts">
withDefaults(
  defineProps<{
    label: string
    variant?: 'success' | 'warning' | 'danger' | 'info' | 'muted' | 'brand'
    dot?: boolean
  }>(),
  { variant: 'muted', dot: true },
)

const variantClass: Record<string, string> = {
  success: 'ef-chip--success',
  warning: 'ef-chip--warning',
  danger: 'ef-chip--danger',
  info: 'ef-chip--info',
  brand: 'ef-chip--brand',
  muted: 'ef-chip--muted',
}
</script>

<template>
  <span class="ef-chip" :class="[variantClass[variant], { 'ef-chip--plain': !dot }]">
    {{ label }}
  </span>
</template>
