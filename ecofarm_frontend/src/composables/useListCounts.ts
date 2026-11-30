import { useQuery } from '@tanstack/vue-query'
import { batchService } from '@/api/services/batch.service'
import { catalogService } from '@/api/services/catalog.service'
import type { BatchListParams } from '@/api/types/batch'

/**
 * Số đếm **toàn hệ thống** cho các dải điểm nhấn của trang danh mục.
 *
 * Vì sao cần: danh sách lô/giống/nhà màng tải theo con trỏ (20 dòng/lần) nên nếu
 * đếm trên dữ liệu đã tải thì con số lớn nhất trong dải chỉ là "20" — người dùng
 * đọc thành tổng của cả hệ thống. Ba endpoint dưới đếm ở server, không phụ thuộc
 * số trang đã tải.
 *
 * Giống dưa / nhà màng: backend đếm bản ghi `is_active = true` (đã ẩn xóa mềm
 * thì không tính) — khớp với định nghĩa "đang dùng" của hai trang này.
 */
export const useBatchCountQuery = (params: BatchListParams = {}) =>
  useQuery({
    queryKey: ['batches', 'count', params],
    queryFn: () => batchService.countBatches(params),
    staleTime: 30_000,
  })

export const useVarietyCountQuery = () =>
  useQuery({
    queryKey: ['varieties', 'count'],
    queryFn: () => catalogService.countVarieties({}),
    staleTime: 30_000,
  })

export const useGreenhouseCountQuery = () =>
  useQuery({
    queryKey: ['greenhouses', 'count'],
    queryFn: () => catalogService.countGreenhouses({}),
    staleTime: 30_000,
  })
