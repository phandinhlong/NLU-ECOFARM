<template>
  <div class="ef-public">
    <div class="ef-public__card">
      <div class="ef-public__brand">
        <span class="ef-brand-icon" aria-hidden="true">
          <FontAwesomeIcon icon="leaf" />
        </span>
        <span>EcoFarm</span>
      </div>
      <RouterView />
    </div>
  </div>
</template>

<style scoped>
.ef-public {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 24px 16px;
  background: var(--ground);
}

.ef-public__card {
  width: 100%;
  max-width: 400px;
  padding: 28px 24px;
  border: 1px solid var(--line);
  border-radius: var(--r-lg);
  background: var(--surface);
}

.ef-public__brand {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 20px;
  font-size: 1rem;
  font-weight: 600;
}
</style>
