import { createRouter, createWebHistory } from 'vue-router'
import { authService } from '@/api/services'
import { useUserStore } from '@/stores'
import type { User } from '@/api/types/auth'
import { clearSessionHint, hasSessionHint, markSession } from '@/utils/session'

declare module 'vue-router' {
  interface RouteMeta {
    requiresAuth?: boolean
    guestOnly?: boolean
    roles?: string[]
    title?: string
    adminArea?: boolean
    farmerArea?: boolean
    breadcrumb?: string[]
  }
}

/** Các role được phép vào khu vực quản trị */
const ADMIN_ROLES = ['ADMIN']
const FARMER_HOME = 'farmer-home'
const NON_ADMIN_HOME = 'batch-activation'

const isFarmerOnly = (user: User) =>
  user.role.includes('FARMER') && !user.role.includes('ENGINEER') && !user.role.includes('ADMIN')

export const homeFor = (user: User) => {
  if (isFarmerOnly(user)) return FARMER_HOME
  if (user.role.includes('ADMIN') || user.role.includes('ENGINEER')) return 'dashboard'
  if (user.role.includes('PACKER')) return 'batch-activation'
  if (user.role.includes('QUALITY_CONTROL')) return 'qc-harvest'
  // USER không có quyền vào dashboard (chỉ ADMIN/ENGINEER). Trước đây fallback
  // về dashboard khiến guard đá ngược về chính homeFor() → redirect loop sau
  // khi đăng nhập. Đáp xuống batch-activation (route đã cho phép USER).
  return NON_ADMIN_HOME
}

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    {
      path: '/login',
      name: 'login',
      component: () => import('@/views/auth/LoginView.vue'),
      meta: { guestOnly: true, title: 'Đăng nhập' },
    },
    {
      path: '/activation/success',
      name: 'activation-success',
      component: () => import('@/views/auth/ActivationSuccess.vue'),
      meta: { title: 'Kích hoạt thành công' },
    },
    {
      path: '/activation/failure',
      name: 'activation-failure',
      component: () => import('@/views/auth/ActivationFailure.vue'),
      meta: { title: 'Kích hoạt thất bại' },
    },
    {
      path: '/forgot-password',
      name: 'forgot-password',
      component: () => import('@/views/auth/ForgotPasswordView.vue'),
      meta: { guestOnly: true, title: 'Quên mật khẩu' },
    },
    {
      path: '/reset-password',
      name: 'reset-password',
      component: () => import('@/views/auth/ResetPasswordView.vue'),
      meta: { guestOnly: true, title: 'Đặt lại mật khẩu' },
    },
    {
      path: '/trace/:code?',
      name: 'customer-trace',
      component: () => import('@/views/trace/CustomerTraceView.vue'),
      meta: { title: 'Truy xuất nguồn gốc', breadcrumb: ['Truy xuất nguồn gốc'] },
    },
    {
      path: '/t/:code',
      name: 'customer-trace-short',
      component: () => import('@/views/trace/CustomerTraceView.vue'),
      meta: { title: 'Truy xuất nguồn gốc', breadcrumb: ['Truy xuất nguồn gốc'] },
    },
    {
      path: '/',
      component: () => import('@/layouts/PublicLayout.vue'),
      meta: { guestOnly: true },
      children: [
        {
          // Mặc định vào /login. Người đã đăng nhập sẽ được guard guestOnly
          // chuyển tiếp về đúng trang theo role.
          path: '',
          redirect: (to) => {
          const userStore = useUserStore();
          const user = userStore.user;
          return user ? { name: homeFor(user) } : { name: 'login' };
        },
        },
        {
          path: 'register',
          name: 'register',
          component: () => import('@/views/auth/LoginView.vue'),
          meta: { title: 'Đăng ký' },
        },
      ],
    },
    {
      path: '/',
      component: () => import('@/layouts/DefaultLayout.vue'),
      meta: { requiresAuth: true, adminArea: true },
      children: [
        {
          path: '',
          redirect: { name: 'dashboard' },
        },
        {
          path: 'dashboard',
          name: 'dashboard',
          component: () => import('@/views/DashboardView.vue'),
          meta: { title: 'Tổng quan', roles: ['ADMIN', 'ENGINEER'], breadcrumb: ['Tổng quan'] },
        },
        {
          path: 'batch-activation',
          name: 'batch-activation',
          component: () => import('@/views/batch/BatchActivationView.vue'),
          meta: { title: 'Kích hoạt lô & In tem', roles: ['PACKER', 'ENGINEER', 'ADMIN', 'USER'], breadcrumb: ['Kích hoạt lô & In tem'] },
        },
        {
          path: 'batches/:id/activation',
          name: 'batch-activation-detail',
          component: () => import('@/views/batch/BatchActivationView.vue'),
          meta: { title: 'Kích hoạt lô & In tem', roles: ['PACKER', 'ENGINEER', 'ADMIN', 'USER'], breadcrumb: ['Kích hoạt lô & In tem'] },
        },
        {
          path: 'qc-harvest',
          name: 'qc-harvest',
          component: () => import('@/views/qc/QcHarvestView.vue'),
          meta: { title: 'Kiểm định chất lượng & Thu hoạch', roles: ['ENGINEER', 'ADMIN', 'QUALITY_CONTROL'], breadcrumb: ['Kiểm định chất lượng & Thu hoạch'] },
        },
        {
          path: 'batches/:id/qc',
          name: 'batch-qc',
          component: () => import('@/views/qc/QcHarvestView.vue'),
          meta: { title: 'Kiểm định chất lượng & Thu hoạch', roles: ['ENGINEER', 'ADMIN', 'QUALITY_CONTROL'], breadcrumb: ['Kiểm định chất lượng & Thu hoạch'] },
        },
        {
          path: 'batches',
          name: 'batches',
          component: () => import('@/views/batches/BatchListView.vue'),
          meta: { title: 'Quản lý lô dưa', roles: ['ENGINEER', 'ADMIN', 'FARMER', 'USER'], breadcrumb: ['Quản lý lô dưa'] },
        },
        {
          path: 'batches/exported',
          name: 'exported-batches',
          component: () => import('@/views/batches/ExportedBatchView.vue'),
          meta: {
            title: 'Lô đã xuất',
            roles: ['ADMIN', 'ENGINEER', 'PACKER', 'QUALITY_CONTROL'],
            breadcrumb: ['Lô đã xuất'],
          },
        },
        {
          path: 'shipments',
          name: 'shipments',
          component: () => import('@/views/shipments/ShipmentListView.vue'),
          meta: {
            title: 'Phiếu xuất kho',
            roles: ['ADMIN', 'ENGINEER', 'PACKER', 'QUALITY_CONTROL'],
            breadcrumb: ['Phiếu xuất kho'],
          },
        },
        {
          path: 'batches/:id',
          name: 'batch-detail',
          component: () => import('@/views/batches/BatchDetailView.vue'),
          meta: { title: 'Chi tiết lô', roles: ['ENGINEER', 'ADMIN', 'FARMER', 'USER'], breadcrumb: ['Quản lý lô dưa', 'Chi tiết lô'] },
        },
        {
          path: 'events/review',
          name: 'event-review',
          component: () => import('@/views/events/EventReviewView.vue'),
          meta: { title: 'Duyệt nhật ký', roles: ['ENGINEER', 'ADMIN'], breadcrumb: ['Duyệt nhật ký'] },
        },
        {
          path: 'farms',
          name: 'farms',
          component: () => import('@/views/PlaceholderView.vue'),
          meta: { title: 'Trang trại', roles: ['ADMIN', 'ENGINEER'], breadcrumb: ['Trang trại'] },
        },
        {
          path: 'greenhouses',
          name: 'greenhouses',
          component: () => import('@/views/catalog/GreenhouseView.vue'),
          meta: { title: 'Nhà màng', roles: ['ADMIN', 'ENGINEER', 'FARMER', 'USER'], breadcrumb: ['Nhà màng'] },
        },
        {
          path: 'varieties',
          name: 'varieties',
          component: () => import('@/views/catalog/VarietyView.vue'),
          meta: { title: 'Giống dưa', roles: ['ADMIN', 'ENGINEER', 'FARMER', 'USER'], breadcrumb: ['Giống dưa'] },
        },
        {
          path: 'certificates',
          name: 'certificates',
          component: () => import('@/views/catalog/CertificateView.vue'),
          meta: { title: 'Chứng nhận', roles: ['ADMIN', 'ENGINEER', 'FARMER', 'USER'], breadcrumb: ['Chứng nhận'] },
        },
      ],
    },
    {
      path: '/farmer',
      component: () => import('@/layouts/FarmerLayout.vue'),
      meta: { requiresAuth: true, farmerArea: true },
      children: [
        {
          path: '',
          name: 'farmer-home',
          component: () => import('@/views/farmer/FarmerDashboardView.vue'),
          meta: { title: 'Lô của tôi', breadcrumb: ['Lô của tôi'] },
        },
        {
          path: 'batches/:id',
          name: 'farmer-batch-detail',
          component: () => import('@/views/farmer/FarmerBatchDetailView.vue'),
          meta: { title: 'Chi tiết lô', breadcrumb: ['Lô của tôi', 'Chi tiết lô'] },
        },
      ],
    },
    {
      path: '/batches/:id/log',
      component: () => import('@/layouts/LogLayout.vue'),
      meta: { requiresAuth: true },
      children: [
        {
          path: '',
          name: 'batch-log',
          component: () => import('@/views/batches/BatchLogView.vue'),
          meta: { title: 'Ghi nhật ký canh tác', breadcrumb: ['Ghi nhật ký canh tác'] },
        },
      ],
    },
    {
      path: '/:pathMatch(.*)*',
      name: 'not-found',
      component: () => import('@/views/NotFoundView.vue'),
    },
  ],
})

const hasRequiredRole = (user: User, roles?: string[]) =>
  !roles?.length || user.role.some((role) => roles.includes(role))

let profileRequest: Promise<User | null> | null = null

/** Lấy hồ sơ người dùng hiện tại (dùng lại session cookie khi tải lại trang) */
const resolveUser = async (force = false): Promise<User | null> => {
  const userStore = useUserStore()
  if (userStore.user) return userStore.user

  // Khách chưa từng đăng nhập: bỏ qua lời gọi /auths/profile để không tạo
  // request 401/400 (console trình duyệt sẽ báo lỗi đỏ) ở các trang guest-only.
  // Các trang cần đăng nhập vẫn luôn kiểm tra để không đá người đang có session ra.
  if (!force && !hasSessionHint()) return null

  profileRequest ??= authService
    .getProfile()
    .then((response) => {
      markSession()
      userStore.setUser(response.data.data)
      return response.data.data
    })
    .catch(() => {
      clearSessionHint()
      userStore.clearUser()
      return null
    })
    .finally(() => {
      profileRequest = null
    })

  return profileRequest
}

router.beforeEach(async (to) => {
  const requiresAuth = to.matched.some((route) => route.meta.requiresAuth)
  const guestOnly = to.matched.some((route) => route.meta.guestOnly)

  if (!requiresAuth && !guestOnly) return true

  const userStore = useUserStore();
  // resolveUser(false) returns null without hitting the API when there is no
  // session hint, so guest-only routes stay request-free for real guests while
  // an existing session still redirects /login to the role home.
  const user = userStore.user ?? (await resolveUser(false));


  if (requiresAuth && !user) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }

  if (guestOnly && user) {
    return { name: homeFor(user) }
  }

  const inAdminArea = to.matched.some((route) => route.meta.adminArea)
  const inFarmerArea = to.matched.some((route) => route.meta.farmerArea)

  if (user && isFarmerOnly(user) && inAdminArea) {
    return { name: FARMER_HOME }
  }

  if (user && !isFarmerOnly(user) && inFarmerArea) {
    return { name: homeFor(user) }
  }

  const requiredRoles = to.matched.flatMap((route) => route.meta.roles ?? [])
  if (user && !hasRequiredRole(user, requiredRoles)) {
    return { name: homeFor(user) }
  }

  return true
})

router.afterEach((to) => {
  document.title = to.meta.title ? `${to.meta.title} | EcoFarm` : 'EcoFarm'
})

export default router
