package jakarta.ecofarm_backend.modules.packaging.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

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
