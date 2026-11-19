package jakarta.ecofarm_backend.modules.packaging.facade;

import jakarta.ecofarm_backend.common.dto.ActorContext;
import jakarta.ecofarm_backend.common.dto.request.ActivateBatchRequest;
import jakarta.ecofarm_backend.common.dto.request.ExportQrLabelsRequest;
import jakarta.ecofarm_backend.common.dto.request.ExtraQrRequest;
import jakarta.ecofarm_backend.common.dto.response.ActivateResponse;
import jakarta.ecofarm_backend.common.dto.response.BaseResponse;
import jakarta.ecofarm_backend.common.dto.response.ExtraQrResponse;
import jakarta.ecofarm_backend.common.dto.response.QrLabelResponse;

public interface PackagingFacade {

    BaseResponse<ActivateResponse> activateBatch(Long batchId, ActivateBatchRequest request, ActorContext actor);

    byte[] exportQrLabels(Long batchId, ExportQrLabelsRequest request, ActorContext actor);

    BaseResponse<ExtraQrResponse> generateExtraQrCodes(Long batchId, ExtraQrRequest request, ActorContext actor);

    BaseResponse<QrLabelResponse> previewQrLabel(Long batchId, Integer serial);
}
