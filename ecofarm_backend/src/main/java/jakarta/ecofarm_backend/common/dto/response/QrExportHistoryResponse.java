package jakarta.ecofarm_backend.common.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Một lần xuất/in tem QR của lô (lấy từ audit log QR_GENERATED / QR_REPRINT).
 */
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QrExportHistoryResponse {
    private Long id;
    private String action;
    private Long actorId;
    private String actorName;
    private Long packageId;
    private String detail;
    private String ipAddr;
    private Long createdAt;
}
