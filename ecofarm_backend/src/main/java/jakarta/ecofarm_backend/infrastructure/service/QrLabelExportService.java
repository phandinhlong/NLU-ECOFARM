package jakarta.ecofarm_backend.infrastructure.service;

import jakarta.ecofarm_backend.common.dto.response.QrLabelResponse;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.Batch;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.QrCode;

import java.util.List;

/**
 * Sinh mã QR ngẫu nhiên và xuất tệp tem PDF / ZPL / CSV (FR-PCK-003, FR-PCK-004).
 */
public interface QrLabelExportService {

    /**
     * Sinh mã QR 24 ký tự base62.
     */
    String generateRandomCode();

    /**
     * URL tra cứu {@code /t/{code}} dựa trên frontend base URL.
     */
    String buildTraceUrl(String frontendBaseUrl, String code);

    /**
     * URL in trên tem. Tem đã ký sẽ mang thêm {@code p} (payload base64url) và
     * {@code s} (chữ ký Ed25519 base64url) để app xác thực offline trước khi gọi API.
     * Tem cũ chưa ký giữ nguyên dạng {@code /t/{code}}.
     */
    String buildTraceUrl(String frontendBaseUrl, QrCode qr);

    /**
     * Đóng gói thông tin tem cho web. Web phải dùng đúng {@code traceUrl} này
     * thay vì tự ghép {@code /t/{batchCode}}, nếu không app Flutter sẽ từ chối
     * vì không đúng định dạng {@code /t/{code 24 ký tự}?p=...&s=...}.
     */
    QrLabelResponse buildLabelPreview(Batch batch, Long packageId, QrCode qr, String frontendBaseUrl);

    byte[] exportPdf(Batch batch, List<QrCode> codes, boolean reprint, String frontendBaseUrl);

    byte[] exportZpl(Batch batch, List<QrCode> codes, boolean reprint, String frontendBaseUrl);

    byte[] exportCsv(Batch batch, List<QrCode> codes, boolean reprint, String frontendBaseUrl);
}
