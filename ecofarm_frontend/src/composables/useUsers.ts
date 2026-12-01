import { useInfiniteQuery } from '@tanstack/vue-query'
import type { Ref } from 'vue'
import { userService } from '@/api/services/user.service'

export const useEngineerSearchQuery = (
  params: Ref<{ keyword?: string }>,
  enabled?: Ref<boolean>,
) =>
  useInfiniteQuery({
    queryKey: ['users', 'engineers', params],
    // Chỉ gọi API khi thật sự cần (ví dụ modal đang mở): kỹ sư không có quyền
    // liệt kê người dùng nên gọi sớm sẽ trả 403.
    enabled: () => (enabled ? enabled.value : true),
    queryFn: ({ pageParam }) =>
      userService.findUsers({
        role: 'ENGINEER',
        keyword: params.value.keyword || undefined,
        lastIndex: pageParam ?? undefined,
      }),
    initialPageParam: null as number | null,
    getNextPageParam: (last) => (last.hasMore ? last.lastIndex : null),
  })
