<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import PageHeader from '@/components/common/PageHeader.vue'
import EfFilterPanel from '@/components/common/EfFilterPanel.vue'
import EfSelect from '@/components/common/EfSelect.vue'
import EfPagination from '@/components/common/EfPagination.vue'
import EfFocusStrip from '@/components/common/EfFocusStrip.vue'
import SoftBadge from '@/components/common/SoftBadge.vue'
import UserFormModal from '@/components/admin/UserFormModal.vue'
import { userService } from '@/api/services/user.service'
import { describeProblem } from '@/api/problem'
import {
  ASSIGNABLE_ROLES,
  ROLE_LABELS,
  sortRoles,
  type AdminUser,
  type AdminUserQuery,
} from '@/api/types/admin'

/**
 * Quản lý người dùng (chỉ ADMIN).
 * Bảng đầy đủ từ 1200px; dưới ngưỡng đó là danh sách thẻ vì bảng 5 cột không
 * vừa màn hình điện thoại/máy tính bảng.
 */
const query = ref<AdminUserQuery>({ page: 0, size: 20 })
const rows = ref<AdminUser[]>([])
const total = ref(0)
const loading = ref(true)
const errorMessage = ref('')
const keyword = ref('')

const roleFilter = ref<string>('')
const statusFilter = ref<string>('')

const roleOptions = [
  { value: '', label: 'Tất cả vai trò' },
  ...ASSIGNABLE_ROLES.map((role) => ({ value: role, label: ROLE_LABELS[role] ?? role })),
  { value: 'USER', label: ROLE_LABELS.USER ?? 'USER' },
]

const statusOptions = [
  { value: '', label: 'Tất cả trạng thái' },
  { value: 'true', label: 'Đang hoạt động' },
  { value: 'false', label: 'Không hoạt động' },
]

/** Có điều kiện lọc đang bật? (dùng cho nhãn "Đang lọc") */
const isFiltering = computed(
  () => Boolean(keyword.value.trim() || roleFilter.value || statusFilter.value),
)

const load = async () => {
  loading.value = true
  errorMessage.value = ''
  try {
    const data = await userService.adminList({
      ...query.value,
      keyword: keyword.value.trim() || undefined,
      role: roleFilter.value || undefined,
      active: statusFilter.value === '' ? undefined : statusFilter.value === 'true',
    })
    rows.value = data.content
    total.value = data.totalElements
  } catch (error) {
    errorMessage.value = describeProblem(error, 'Không tải được danh sách người dùng.')
    rows.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

onMounted(load)

watch([roleFilter, statusFilter], () => {
  query.value.page = 0
  load()
})

let searchTimer: ReturnType<typeof setTimeout> | undefined
watch(keyword, () => {
  clearTimeout(searchTimer)
  searchTimer = setTimeout(() => {
    query.value.page = 0
    load()
  }, 300)
})

const changePage = (page: number) => {
  query.value.page = page
  load()
}

const changeSize = (size: number) => {
  query.value.size = size
  query.value.page = 0
  load()
}

const resetFilters = () => {
  keyword.value = ''
  roleFilter.value = ''
  statusFilter.value = ''
}

/* ------------------------------------------------------------------ modal */

const modalOpen = ref(false)
const editing = ref<AdminUser | null>(null)

const openCreate = () => {
  editing.value = null
  modalOpen.value = true
}

const openEdit = (user: AdminUser) => {
  editing.value = user
  modalOpen.value = true
}

const onSaved = () => load()

/* --------------------------------------------------------------- helpers */

const roleLabel = (role: string) => ROLE_LABELS[role] ?? role

/** Mili-giây epoch → dd/mm/yyyy (formatDate của hệ thống nhận chuỗi ISO). */
const formatDay = (ms: number | null): string => {
  if (!ms) return '—'
  const d = new Date(ms)
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${pad(d.getDate())}/${pad(d.getMonth() + 1)}/${d.getFullYear()}`
}

/** Số liệu tổng cho dải nhắn ở đầu trang (tính trên trang hiện tại + tổng). */
const focus = computed(() => {
  const locked = rows.value.filter((row) => !row.active).length
  const admins = rows.value.filter((row) => row.roles.includes('ADMIN')).length
  return {
    leadLabel: 'Tổng tài khoản',
    leadValue: String(total.value),
    leadHint: isFiltering.value ? 'khớp bộ lọc hiện tại' : 'toàn hệ thống',
    items: [
      { label: 'Đang hoạt động', value: String(rows.value.length - locked) },
      { label: 'Không hoạt động (trang này)', value: String(locked), tone: locked ? ('warn' as const) : undefined },
      { label: 'Quản trị viên (trang này)', value: String(admins) },
    ],
  }
})
</script>

<template>
  <div class="ef-page">
    <PageHeader
      title="Quản lý người dùng"
      subtitle="Tạo tài khoản, gán vai trò, khoá/mở khoá và cấp lại mật khẩu."
      :breadcrumb="['Quản trị', 'Người dùng']"
    >
      <template #actions>
        <button type="button" class="btn btn-primary" @click="openCreate">
          + Thêm người dùng
        </button>
      </template>
    </PageHeader>

    <EfFocusStrip
      :lead-label="focus.leadLabel"
      :lead-value="focus.leadValue"
      :lead-hint="focus.leadHint"
      :items="focus.items"
      tone="tech"
    />

    <EfFilterPanel :active="isFiltering" @reset="resetFilters">
      <div class="users-filters">
        <div class="users-filters__field">
          <label class="ef-label" for="users-keyword">Tìm theo tên hoặc email</label>
          <input
            id="users-keyword"
            v-model="keyword"
            class="ef-input"
            type="search"
            placeholder="vd: nguyen van a"
          />
        </div>
        <div class="users-filters__field">
          <span class="ef-label">Vai trò</span>
          <EfSelect v-model="roleFilter" :options="roleOptions" placeholder="Tất cả vai trò" />
        </div>
        <div class="users-filters__field">
          <span class="ef-label">Trạng thái</span>
          <EfSelect v-model="statusFilter" :options="statusOptions" placeholder="Tất cả trạng thái" />
        </div>
      </div>
    </EfFilterPanel>

    <div v-if="errorMessage" class="ef-alert ef-alert--danger" role="alert">
      {{ errorMessage }}
      <button type="button" class="btn btn-sm btn-outline-secondary ms-2" @click="load">
        Thử lại
      </button>
    </div>

    <div v-if="loading" class="ef-skeleton-stack" aria-hidden="true">
      <div v-for="n in 4" :key="n" class="ef-skeleton" style="height: 64px"></div>
    </div>

    <div v-else-if="!rows.length" class="ef-empty">
      <div class="ef-empty__icon"><FontAwesomeIcon icon="users" aria-hidden="true" /></div>
      <p class="ef-empty__title">Không có tài khoản nào khớp</p>
      <p class="ef-empty__text">Thử xoá bộ lọc, hoặc thêm người dùng mới.</p>
    </div>

    <template v-else>
      <!-- Từ 1200px: bảng đầy đủ -->
      <div class="users-table">
        <table class="table align-middle">
          <thead>
            <tr>
              <th scope="col">Người dùng</th>
              <th scope="col">Vai trò</th>
              <th scope="col">Trạng thái</th>
              <th scope="col">Ngày tạo</th>
              <th scope="col" class="text-end">Thao tác</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="user in rows" :key="user.id">
              <td>
                <div class="users-cell">
                  <span class="users-cell__name">{{ user.fullName || '—' }}</span>
                  <span class="users-cell__email">{{ user.email }}</span>
                </div>
              </td>
              <td>
                <div class="users-roles">
                  <SoftBadge
                    v-for="role in sortRoles(user.roles)"
                    :key="role"
                    :label="roleLabel(role)"
                    :variant="role === 'ADMIN' ? 'brand' : 'muted'"
                  />
                </div>
              </td>
              <td>
                <SoftBadge
                  :variant="user.active ? 'success' : 'danger'"
                  :label="user.active ? 'Đang hoạt động' : 'Không hoạt động'"
                />
              </td>
              <td class="text-nowrap">{{ formatDay(user.createdAt) }}</td>
              <td class="text-end">
                <button type="button" class="btn btn-sm btn-outline-secondary" @click="openEdit(user)">
                  Xem &amp; sửa
                </button>
              </td>
            </tr>
          </tbody>
        </table>
      </div>

      <!-- Dưới 1200px: thẻ, mỗi thẻ một người -->
      <div class="users-cards">
        <article v-for="user in rows" :key="user.id" class="ef-mcard">
          <div class="ef-mcard__head">
            <span class="ef-mcard__code">{{ user.fullName || user.email }}</span>
            <SoftBadge
              :variant="user.active ? 'success' : 'danger'"
              :label="user.active ? 'Đang hoạt động' : 'Không hoạt động'"
            />
          </div>
          <div class="ef-mcard__meta">
            <div><dt>Email</dt><dd>{{ user.email }}</dd></div>
            <div>
              <dt>Vai trò</dt>
              <dd>{{ sortRoles(user.roles).map(roleLabel).join(' · ') }}</dd>
            </div>
          </div>
          <div class="ef-mcard__actions">
            <button type="button" class="btn btn-sm btn-outline-secondary" @click="openEdit(user)">
              Xem &amp; sửa
            </button>
          </div>
        </article>
      </div>

      <EfPagination
        :page="query.page ?? 0"
        :size="query.size ?? 20"
        :total="total"
        unit="tài khoản"
        :loading="loading"
        @update:page="changePage"
        @update:size="changeSize"
      />
    </template>

    <UserFormModal v-model="modalOpen" :user="editing" @saved="onSaved" />
  </div>
</template>

<style scoped>
.users-filters {
  display: grid;
  grid-template-columns: minmax(0, 1.4fr) minmax(0, 1fr) minmax(0, 1fr);
  gap: 12px;
  width: 100%;
}

@media (max-width: 991.98px) {
  .users-filters {
    grid-template-columns: 1fr;
  }
}

.users-filters__field {
  display: flex;
  flex-direction: column;
  gap: 6px;
  min-width: 0;
}

.users-table {
  display: none;
  width: 100%;
  padding: 4px 12px;
  border: 1px solid var(--line);
  border-radius: var(--r-lg);
  background: var(--surface);
  overflow-x: auto;
}

.users-table table {
  width: 100%;
  min-width: 720px;
  margin: 0;
  font-size: var(--fs-sm);
}

.users-table thead th {
  padding: 12px 10px;
  font-size: var(--fs-xs);
  font-weight: 600;
  text-transform: uppercase;
  letter-spacing: 0.04em;
  color: var(--ink-500);
  border-bottom: 1px solid var(--line);
  background: transparent;
}

.users-table tbody td {
  padding: 12px 10px;
  border-bottom: 1px solid var(--line);
  vertical-align: middle;
}

.users-table tbody tr:last-child td {
  border-bottom: 0;
}

.users-cell {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.users-cell__name {
  font-weight: 600;
  color: var(--ink-900);
}

.users-cell__email {
  font-size: var(--fs-xs);
  color: var(--ink-600);
  overflow-wrap: anywhere;
}

.users-roles {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
}

.users-cards {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.ef-mcard__meta dt {
  font-size: var(--fs-xs);
  color: var(--ink-500);
}

.ef-mcard__meta dd {
  margin: 2px 0 0;
  font-size: var(--fs-sm);
  color: var(--ink-800, var(--ink-900));
  overflow-wrap: anywhere;
}

.ef-mcard__actions {
  display: flex;
  gap: 8px;
  padding-top: 10px;
  border-top: 1px solid var(--line);
}

.ef-mcard__actions .btn {
  min-height: 40px;
  flex: 1 1 auto;
}

@media (min-width: 1200px) {
  .users-table {
    display: block;
  }

  .users-cards {
    display: none;
  }
}
</style>
