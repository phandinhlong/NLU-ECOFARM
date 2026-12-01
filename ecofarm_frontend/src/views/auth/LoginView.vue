<script setup lang="ts">
import { ref } from 'vue'
import { useRoute } from 'vue-router'
import LoginForm from '@/components/auth/LoginForm.vue'
import RegisterForm from '@/components/auth/RegisterForm.vue'

// /login và /register dùng chung một màn hình; chỉ khác trạng thái ban đầu.
const route = useRoute()
const mode = ref<'login' | 'register'>(route.name === 'register' ? 'register' : 'login')
</script>

<template>
  <div class="ef-auth">
    <main class="ef-auth__main">
      <div class="ef-auth__card">
        <LoginForm v-if="mode === 'login'" @switch-to-register="mode = 'register'" />
        <RegisterForm v-else @switch-to-login="mode = 'login'" />
      </div>

      <ul class="ef-auth__trust">
        <li><FontAwesomeIcon icon="list-check" aria-hidden="true" /> Nhật ký có kiểm duyệt</li>
        <li><FontAwesomeIcon icon="shield-halved" aria-hidden="true" /> Chuẩn VietGAP</li>
        <li><FontAwesomeIcon icon="box-open" aria-hidden="true" /> Neo Merkle &amp; tem QR</li>
      </ul>

      <p class="ef-auth__legal">© 2026 NLU-ECOFARM</p>
    </main>
  </div>
</template>
