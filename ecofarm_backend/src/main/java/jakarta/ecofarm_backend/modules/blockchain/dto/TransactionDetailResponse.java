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
public class TransactionDetailResponse {
    String txHash;
    String explorerUrl;
    String from;
    String to;
    String rawInputHex;
    String decodedPayload;
    String status;
    Long blockNumber;
    Long gasUsed;
    @Positive
    Long confirmations;
}