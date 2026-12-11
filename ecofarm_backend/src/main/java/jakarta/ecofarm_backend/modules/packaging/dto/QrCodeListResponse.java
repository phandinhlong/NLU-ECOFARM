package jakarta.ecofarm_backend.modules.packaging.dto;

import jakarta.ecofarm_backend.common.dto.response.PageResponse;
import jakarta.ecofarm_backend.common.enums.QrCodeStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.List;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QrCodeListResponse {

    private Long batchId;
    private String batchCode;
    private Integer declaredUnitCount;
    private Long totalCodes;
    private Long totalScans;
    private PageResponse<QrCodeItem> page;

    @Getter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class QrCodeItem {
        private Long id;
        private Long packageId;
        private String qrCode;
        private QrCodeStatus status;
        private Long generatedAt;
        private Long activatedAt;
        private Long scanCount;
        private String traceUrl;
    }

    public static QrCodeListResponse empty(Long batchId, String batchCode) {
        return QrCodeListResponse.builder()
                .batchId(batchId)
                .batchCode(batchCode)
                .declaredUnitCount(0)
                .totalCodes(0L)
                .totalScans(0L)
                .page(new PageResponse<>(List.of(), 0, 20, 0))
                .build();
    }
}
