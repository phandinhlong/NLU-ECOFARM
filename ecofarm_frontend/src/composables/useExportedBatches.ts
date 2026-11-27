import { useInfiniteQuery } from '@tanstack/vue-query'
import type { Ref } from 'vue'
import { batchService } from '@/api/services/batch.service'
import type { ExportedBatchParams } from '@/api/types/batch'

export const useExportedBatchesQuery = (params: Ref<ExportedBatchParams>) =>
  useInfiniteQuery({
    queryKey: ['exported-batches', params],
    queryFn: ({ pageParam }) =>
      batchService.listExportedBatches({ ...params.value, lastIndex: pageParam }),
    initialPageParam: undefined as number | undefined,
    getNextPageParam: (lastPage) => (lastPage.hasMore ? (lastPage.lastIndex ?? undefined) : undefined),
  })
