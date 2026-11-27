import { useInfiniteQuery, useMutation, useQuery, useQueryClient } from '@tanstack/vue-query'
import type { Ref } from 'vue'
import { batchService } from '@/api/services/batch.service'
import { shipmentService } from '@/api/services/shipment.service'
import type {
  ShipmentCreateInput,
  ShipmentListParams,
  ShipmentUpdateInput,
} from '@/api/types/shipment'

type TransitionAction = 'dispatch' | 'receive' | 'cancel'

const transitions: Record<TransitionAction, (id: number) => Promise<unknown>> = {
  dispatch: shipmentService.dispatchShipment,
  receive: shipmentService.receiveShipment,
  cancel: shipmentService.cancelShipment,
}

/** Chỉ lô đã kích hoạt hoặc đang xuất kho mới được lập phiếu xuất kho. */
export const useShipmentBatchOptionsQuery = () =>
  useQuery({
    queryKey: ['shipment-batch-options'],
    queryFn: async () => {
      const [active, shipped] = await Promise.all([
        batchService.listBatches({ status: 'ACTIVE' }),
        batchService.listBatches({ status: 'SHIPPED' }),
      ])
      return [...active.content, ...shipped.content]
    },
  })

export const useShipmentsQuery = (params: Ref<ShipmentListParams>) =>
  useInfiniteQuery({
    queryKey: ['shipments', params],
    queryFn: ({ pageParam }) =>
      shipmentService.listShipments({ ...params.value, lastIndex: pageParam }),
    initialPageParam: undefined as number | undefined,
    getNextPageParam: (lastPage) => (lastPage.hasMore ? (lastPage.lastIndex ?? undefined) : undefined),
  })

export const useBatchShipmentsQuery = (
  batchId: Ref<number>,
  enabled: () => boolean = () => true,
) =>
  useQuery({
    queryKey: ['shipments', 'batch', batchId],
    queryFn: () => shipmentService.listShipmentsByBatch(batchId.value),
    enabled,
  })

export const useCreateShipmentMutation = () => {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (input: ShipmentCreateInput) => shipmentService.createShipment(input),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['shipments'] }),
  })
}

export const useUpdateShipmentMutation = () => {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ id, input }: { id: number; input: ShipmentUpdateInput }) =>
      shipmentService.updateShipment(id, input),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['shipments'] }),
  })
}

export const useShipmentTransitionMutation = () => {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ id, action }: { id: number; action: TransitionAction }) =>
      transitions[action](id),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['shipments'] }),
  })
}
