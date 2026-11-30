<template>
  <div class="ef-boot" role="status" aria-live="polite">
    <span class="ef-boot__mark" aria-hidden="true">
      <FontAwesomeIcon icon="leaf" />
    </span>
    <span class="ef-boot__text">Đang tải EcoFarm…</span>
  </div>
</template>

<style scoped>
.ef-boot {
  position: fixed;
  inset: 0;
  z-index: 9999;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 14px;
  background: var(--ground);
}

.ef-boot__mark {
  display: grid;
  place-items: center;
  width: 44px;
  height: 44px;
  border-radius: 12px;
  background: var(--brand-600);
  color: #fff;
  font-size: 1.1rem;
  animation: ef-boot-pulse 1.6s var(--ease-out) infinite;
}

.ef-boot__text {
  font-size: var(--fs-xs);
  color: var(--ink-500);
}

@keyframes ef-boot-pulse {
  0%,
  100% {
    transform: scale(1);
    opacity: 1;
  }
  50% {
    transform: scale(0.94);
    opacity: 0.86;
  }
}

@media (prefers-reduced-motion: reduce) {
  .ef-boot__mark {
    animation: none;
  }
}
</style>
