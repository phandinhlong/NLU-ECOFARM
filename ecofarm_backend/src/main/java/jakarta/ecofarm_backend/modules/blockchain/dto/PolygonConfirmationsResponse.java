package jakarta.ecofarm_backend.modules.blockchain.dto;

import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Setter
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PolygonConfirmationsResponse {
    String txHash;
    @Positive
    Integer confirmations;
    String explorerUrl;
}