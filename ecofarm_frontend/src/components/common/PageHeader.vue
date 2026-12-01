<script setup lang="ts">
defineProps<{
  title: string
  subtitle?: string
  breadcrumb?: string[]
}>()
</script>

<template>
  <header class="ef-page-head">
    <div class="ef-page-head__text">
      <nav v-if="breadcrumb?.length" class="ef-breadcrumb" aria-label="Đường dẫn">
        <template v-for="(item, index) in breadcrumb" :key="`${item}-${index}`">
          <span v-if="index < breadcrumb.length - 1">{{ item }}</span>
          <span v-if="index < breadcrumb.length - 1" aria-hidden="true">/</span>
          <span v-else aria-current="page">{{ item }}</span>
        </template>
      </nav>
      <h1 class="ef-page-title">{{ title }}</h1>
      <p v-if="subtitle" class="ef-page-sub">{{ subtitle }}</p>
    </div>
    <div v-if="$slots.actions" class="ef-page-actions">
      <slot name="actions" />
    </div>
  </header>
</template>
