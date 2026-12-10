package jakarta.ecofarm_backend.modules.blockchain.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecallResponse {
    private Long id;
    private Long version;
    private Boolean active;
    private Long createdAt;
    private Long updatedAt;
    private String reason;
    private String revokeTxHash;
}