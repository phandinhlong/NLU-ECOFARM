<template>
  <main class="ef-gate">
    <div class="ef-gate__card">
      <div class="ef-gate__code">404 <span class="ef-gate__code-suffix">- Not Found</span></div>
      <h1 class="ef-gate__title">Không tìm thấy trang</h1>
      <p class="ef-help mb-4">Không tìm thấy trang bạn yêu cầu.</p>
      <div class="d-flex flex-wrap gap-2">
        <BButton to="/dashboard" variant="primary" class="flex-grow-1">Về trang chủ</BButton>
        <BButton to="/login" variant="outline-secondary" class="flex-grow-1">Đăng nhập</BButton>
      </div>
    </div>
  </main>
</template>
