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

    private Integer signedCodes;

    private Integer fromSerial;

    private Integer toSerial;

    private Long totalScans;

    private PageResponse<QrCodeItem> page;

    @Getter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class QrCodeItem {
        private Long packageId;
        private Integer serial;
        private String code;
        private QrCodeStatus status;
        private Boolean signed;
        private Long signedAt;
        private Long printedAt;
        private Integer scanCount;
        private Long lastScannedAt;
        private Integer reprintCount;
        private String traceUrl;
    }

    public static QrCodeListResponse empty(Long batchId, String batchCode) {
        return QrCodeListResponse.builder()
                .batchId(batchId)
                .batchCode(batchCode)
                .declaredUnitCount(0)
                .totalCodes(0L)
                .signedCodes(0)
                .fromSerial(0)
                .toSerial(0)
                .totalScans(0L)
                .page(new PageResponse<>(List.of(), 0, 20, 0))
                .build();
    }
}
