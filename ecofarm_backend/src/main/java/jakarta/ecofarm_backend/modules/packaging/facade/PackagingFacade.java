package jakarta.ecofarm_backend.modules.packaging.facade;

import jakarta.ecofarm_backend.common.dto.ActorContext;
import jakarta.ecofarm_backend.common.dto.request.ActivateBatchRequest;
import jakarta.ecofarm_backend.common.dto.request.ExportedBatchCriteria;
import jakarta.ecofarm_backend.common.dto.request.ExportQrLabelsRequest;
import jakarta.ecofarm_backend.common.dto.request.ExtraQrRequest;
import jakarta.ecofarm_backend.common.dto.response.ActivateResponse;
import jakarta.ecofarm_backend.common.dto.response.BaseResponse;
import jakarta.ecofarm_backend.common.dto.response.CursorPageResponse;
import jakarta.ecofarm_backend.common.dto.response.QrCodeListResponse;
import jakarta.ecofarm_backend.common.dto.response.ExportedBatchResponse;
import jakarta.ecofarm_backend.common.dto.response.ExtraQrResponse;
import jakarta.ecofarm_backend.common.dto.response.QrExportHistoryResponse;
import jakarta.ecofarm_backend.common.dto.response.QrLabelResponse;

public interface PackagingFacade {

    BaseResponse<ActivateResponse> activateBatch(Long batchId, ActivateBatchRequest request, ActorContext actor);

    byte[] exportQrLabels(Long batchId, ExportQrLabelsRequest request, ActorContext actor);

    BaseResponse<ExtraQrResponse> generateExtraQrCodes(Long batchId, ExtraQrRequest request, ActorContext actor);

    BaseResponse<QrLabelResponse> previewQrLabel(Long batchId, Integer serial);

    BaseResponse<java.util.List<QrLabelResponse>> listQrLabels(Long batchId);

    BaseResponse<QrCodeListResponse> findQrCodesPage(Long batchId, int page, int size, String keyword);

    BaseResponse<CursorPageResponse<ExportedBatchResponse>> findExportedBatches(ExportedBatchCriteria criteria);

    BaseResponse<java.util.List<QrExportHistoryResponse>> findQrExportHistory(Long batchId);
}
