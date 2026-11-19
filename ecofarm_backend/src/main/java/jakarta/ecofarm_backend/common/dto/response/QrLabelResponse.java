package jakarta.ecofarm_backend.common.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Thông tin một tem QR để web hiển thị/in đúng URL mà app Flutter xác thực.
 */
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QrLabelResponse {
    private Long batchId;
    private String batchCode;
    private Long packageId;
    private Integer serial;
    private String code;
    private String traceUrl;
    private Boolean signed;
    private Long signedAt;
}
