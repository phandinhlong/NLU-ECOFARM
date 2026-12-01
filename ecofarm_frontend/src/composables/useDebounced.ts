import { onScopeDispose, ref, watch, type Ref } from 'vue'

/**
 * Trả về một bản sao của giá trị chỉ cập nhật sau khi người dùng ngừng gõ.
 *
 * Dùng cho ô tìm kiếm: lọc ngay khi ngừng gõ 300ms thay vì bắt người dùng bấm
 * thêm nút "Lọc dữ liệu" — mỗi lần lọc thừa là một lần bấm thừa.
 */
export function useDebounced<T>(source: Ref<T>, delay = 300): Ref<T> {
  const out = ref(source.value) as Ref<T>
  let timer: ReturnType<typeof setTimeout> | undefined

  watch(source, (value) => {
    if (timer) clearTimeout(timer)
    timer = setTimeout(() => {
      out.value = value
    }, delay)
  })

  onScopeDispose(() => {
    if (timer) clearTimeout(timer)
  })

  return out
}
