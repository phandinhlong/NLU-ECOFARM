package jakarta.ecofarm_backend.common.dto.response;

import lombok.*;

@Builder
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class AnchorStatus {
    Long batchId;
    String batchStatus;
    SnapshotInfo snapshot;
    PrivateChainStatus privateChain;
    PublicChainStatus publicChain;
    Integer attempts;
    String lastError;
    Long nextAttemptAt;

}
