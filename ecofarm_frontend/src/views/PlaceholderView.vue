<script setup lang="ts">
import { useRoute } from 'vue-router'

const route = useRoute()
const title = (route.meta.title as string | undefined) ?? String(route.name ?? '')
</script>

<template>
  <div class="ef-page">
    <header class="ef-page-head">
      <div>
        <h1 class="ef-page-title">{{ title }}</h1>
        <p class="ef-page-sub">Đang xây dựng: {{ title }} ({{ route.path }})</p>
      </div>
    </header>

    <div class="ef-empty">
      <div class="ef-empty__icon">
        <FontAwesomeIcon icon="circle-info" aria-hidden="true" />
      </div>
      <p class="ef-empty__title">Tính năng đang được phát triển</p>
      <p class="ef-empty__text">Màn hình này sẽ sớm được bổ sung.</p>
    </div>
  </div>
</template>
