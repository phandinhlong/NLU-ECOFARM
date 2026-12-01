package jakarta.ecofarm_backend.infrastructure.service;

import jakarta.ecofarm_backend.common.dto.response.QrLabelResponse;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.Batch;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.QrCode;

import java.util.List;

public interface QrLabelExportService {

    String generateRandomCode();

    String buildTraceUrl(String frontendBaseUrl, String code);

    String buildTraceUrl(String frontendBaseUrl, QrCode qr);

    QrLabelResponse buildLabelPreview(Batch batch, Long packageId, QrCode qr, String frontendBaseUrl);

    byte[] exportPdf(Batch batch, List<QrCode> codes, boolean reprint, String frontendBaseUrl);

    byte[] exportZpl(Batch batch, List<QrCode> codes, boolean reprint, String frontendBaseUrl);

    byte[] exportCsv(Batch batch, List<QrCode> codes, boolean reprint, String frontendBaseUrl);
}
