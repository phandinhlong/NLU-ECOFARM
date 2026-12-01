<script setup lang="ts">
defineProps<{ title?: string; subtitle?: string }>()
</script>

<template>
  <div class="ef-brand-head">
    <div class="ef-brand-head__top">
      <span class="ef-brand-head__mark">
        <svg
          width="18"
          height="18"
          fill="none"
          stroke="currentColor"
          stroke-linecap="round"
          stroke-linejoin="round"
          stroke-width="1.8"
          viewBox="0 0 24 24"
          aria-hidden="true"
        >
          <path d="M11 20A7 7 0 0 1 9.8 6.1C15.5 5 17 4.48 19 2c1 2 2 4.18 2 8 0 5.5-4.78 10-10 10Z" />
          <path d="M2 21c0-3 1.85-5.36 5.08-6C9.5 14.52 12 13 13 12" />
        </svg>
      </span>
      <span class="ef-brand-head__name">EcoFarm</span>
    </div>

    <h1 v-if="title" class="ef-brand-head__title">{{ title }}</h1>
    <p v-if="subtitle" class="ef-brand-head__sub">{{ subtitle }}</p>
  </div>
</template>

<style scoped>
.ef-brand-head {
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
}

.ef-brand-head__top {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 9px;
}

.ef-brand-head__mark {
  display: grid;
  place-items: center;
  width: 32px;
  height: 32px;
  border-radius: 9px;
  background: var(--brand-600);
  color: #fff;
  flex: 0 0 auto;
}

.ef-brand-head__name {
  font-size: 1.0625rem;
  font-weight: 600;
  letter-spacing: -0.015em;
  color: var(--ink-900);
}

.ef-brand-head__title {
  margin-top: 18px;
  font-size: 1.375rem;
  font-weight: 600;
  letter-spacing: -0.02em;
}

.ef-brand-head__sub {
  margin-top: 4px;
  font-size: var(--fs-xs);
  color: var(--ink-500);
}
</style>
