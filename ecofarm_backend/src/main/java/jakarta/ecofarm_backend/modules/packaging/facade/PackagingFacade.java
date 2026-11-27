package jakarta.ecofarm_backend.modules.packaging.facade;

import jakarta.ecofarm_backend.common.dto.ActorContext;
import jakarta.ecofarm_backend.common.dto.request.ActivateBatchRequest;
import jakarta.ecofarm_backend.common.dto.request.ExportedBatchCriteria;
import jakarta.ecofarm_backend.common.dto.request.ExportQrLabelsRequest;
import jakarta.ecofarm_backend.common.dto.request.ExtraQrRequest;
import jakarta.ecofarm_backend.common.dto.response.ActivateResponse;
import jakarta.ecofarm_backend.common.dto.response.BaseResponse;
import jakarta.ecofarm_backend.common.dto.response.CursorPageResponse;
import jakarta.ecofarm_backend.common.dto.response.ExportedBatchResponse;
import jakarta.ecofarm_backend.common.dto.response.ExtraQrResponse;
import jakarta.ecofarm_backend.common.dto.response.QrExportHistoryResponse;
import jakarta.ecofarm_backend.common.dto.response.QrLabelResponse;

public interface PackagingFacade {

    BaseResponse<ActivateResponse> activateBatch(Long batchId, ActivateBatchRequest request, ActorContext actor);

    byte[] exportQrLabels(Long batchId, ExportQrLabelsRequest request, ActorContext actor);

    BaseResponse<ExtraQrResponse> generateExtraQrCodes(Long batchId, ExtraQrRequest request, ActorContext actor);

    BaseResponse<QrLabelResponse> previewQrLabel(Long batchId, Integer serial);

    /**
     * Liệt kê toàn bộ tem QR của lô (1 tem/đơn vị đóng gói). Tem chưa có sẽ được
     * sinh và ký theo Merkle snapshot giống endpoint xem trước.
     */
    BaseResponse<java.util.List<QrLabelResponse>> listQrLabels(Long batchId);

    /**
     * Danh sách lô đã xuất ra thị trường (ACTIVE/SHIPPED) kèm tình trạng tem QR
     * (tổng/đã in/chưa in/số lần in lại) và trạng thái neo blockchain.
     */
    BaseResponse<CursorPageResponse<ExportedBatchResponse>> findExportedBatches(ExportedBatchCriteria criteria);

    /** Lịch sử xuất/in tem QR của lô (audit log QR_GENERATED / QR_REPRINT). */
    BaseResponse<java.util.List<QrExportHistoryResponse>> findQrExportHistory(Long batchId);
}
