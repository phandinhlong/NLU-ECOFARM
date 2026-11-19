package jakarta.ecofarm_backend.common.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Builder
@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class PublicTrace {
    String code;
    BatchInfo batch;
    VarietyInfo variety;
    GreenhouseInfo greenhouse;
    List<CertificateInfo> certificates;
    QcMetricInfo metrics;
    List<EventData> timeline;
    BlockchainStatus blockchain;
    AuthenticityInfo authenticity;
    RecallInfo recall;
    ScanInfo scanInfo;

}
