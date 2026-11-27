import axios from '@/api/clients/axios'
import { API_V1 } from '@/api/constants'
import type { ApiResponse } from '@/api/types/common'
import type { CursorPageResponse } from '@/api/types/batch'
import type {
  Shipment,
  ShipmentCreateInput,
  ShipmentListParams,
  ShipmentUpdateInput,
} from '@/api/types/shipment'

export const shipmentService = {
  listShipments: (params: ShipmentListParams) =>
    axios
      .get<ApiResponse<CursorPageResponse<Shipment>>>(`${API_V1}/shipments`, { params })
      .then((r) => r.data.data),

  getShipment: (id: number) =>
    axios.get<ApiResponse<Shipment>>(`${API_V1}/shipments/${id}`).then((r) => r.data.data),

  listShipmentsByBatch: (batchId: number) =>
    axios
      .get<ApiResponse<Shipment[]>>(`${API_V1}/shipments/batch/${batchId}`)
      .then((r) => r.data.data),

  createShipment: (input: ShipmentCreateInput) =>
    axios.post<ApiResponse<Shipment>>(`${API_V1}/shipments`, input).then((r) => r.data.data),

  updateShipment: (id: number, input: ShipmentUpdateInput) =>
    axios.patch<ApiResponse<Shipment>>(`${API_V1}/shipments/${id}`, input).then((r) => r.data.data),

  dispatchShipment: (id: number) =>
    axios.post<ApiResponse<Shipment>>(`${API_V1}/shipments/${id}/dispatch`).then((r) => r.data.data),

  receiveShipment: (id: number) =>
    axios.post<ApiResponse<Shipment>>(`${API_V1}/shipments/${id}/receive`).then((r) => r.data.data),

  cancelShipment: (id: number) =>
    axios.post<ApiResponse<Shipment>>(`${API_V1}/shipments/${id}/cancel`).then((r) => r.data.data),
}
