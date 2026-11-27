<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useEngineerSearchQuery } from '@/composables/useUsers'
import { useReassignApproverMutation } from '@/composables/useEventReview'

const props = defineProps<{
  modelValue: boolean
  eventId: number
}>()

const emit = defineEmits<{
  (e: 'update:modelValue', value: boolean): void
  (e: 'success'): void
}>()

const mutation = useReassignApproverMutation()

const keyword = ref('')
const debouncedKeyword = ref('')
const engineerId = ref<number | null>(null)

let timer: ReturnType<typeof setTimeout> | undefined

watch(keyword, (value) => {
  clearTimeout(timer)
  timer = setTimeout(() => {
    debouncedKeyword.value = value
  }, 300)
})

const params = computed(() => ({ keyword: debouncedKeyword.value }))
const isOpen = computed(() => props.modelValue)
const { data, isLoading, hasNextPage, isFetchingNextPage, fetchNextPage } =
  useEngineerSearchQuery(params, isOpen)

const engineers = computed(() => data.value?.pages.flatMap((page) => page.content) ?? [])

const canSubmit = computed(() => engineerId.value !== null && !mutation.isPending.value)

watch(
  () => props.modelValue,
  (open) => {
    if (!open) return
    mutation.reset()
    keyword.value = ''
    debouncedKeyword.value = ''
    engineerId.value = null
  },
)

const onSubmit = () => {
  if (!canSubmit.value) return
  mutation.mutate(
    { id: props.eventId, input: { engineerId: engineerId.value as number } },
    {
      onSuccess: () => {
        emit('success')
        emit('update:modelValue', false)
      },
    },
  )
}
</script>

<template>
  <BModal
    :model-value="modelValue"
    title="Chuyển người duyệt"
    ok-title="Chuyển"
    cancel-title="Hủy"
    :ok-loading="mutation.isPending.value"
    :ok-disabled="!canSubmit"
    @ok.prevent="onSubmit"
    centered
    @update:model-value="emit('update:modelValue', $event)"
  >
    <div class="ef-stack">
      <BFormInput v-model="keyword" placeholder="Tìm theo họ tên hoặc email" aria-label="Tìm kỹ sư" />

      <div v-if="isLoading" class="ef-skeleton-stack" aria-hidden="true">
        <div class="ef-skeleton" style="height: 44px"></div>
        <div class="ef-skeleton" style="height: 44px"></div>
      </div>

      <div v-else-if="engineers.length === 0" class="ef-empty ef-empty--compact">
        <p class="ef-empty__title">Không tìm thấy kỹ sư</p>
      </div>

      <div v-else class="ef-picklist">
        <button
          v-for="engineer in engineers"
          :key="engineer.id"
          type="button"
          class="ef-picklist__item"
          :class="{ 'is-active': engineerId === engineer.id }"
          :aria-pressed="engineerId === engineer.id"
          @click="engineerId = engineer.id"
        >
          <span class="ef-picklist__title">{{ engineer.fullName }}</span>
          <span class="ef-picklist__sub">{{ engineer.email }}</span>
        </button>

        <BButton
          v-if="hasNextPage"
          variant="outline-secondary"
          size="sm"
          :disabled="isFetchingNextPage"
          @click="fetchNextPage()"
        >
          {{ isFetchingNextPage ? 'Đang tải...' : 'Tải thêm' }}
        </BButton>
      </div>

      <BAlert v-if="mutation.isError.value" variant="danger" class="mb-0">
        Chuyển người duyệt thất bại: {{ mutation.error.value?.message }}
      </BAlert>
    </div>
  </BModal>
</template>
