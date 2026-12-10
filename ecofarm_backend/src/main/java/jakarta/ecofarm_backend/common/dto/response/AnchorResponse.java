package jakarta.ecofarm_backend.common.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Builder
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class AnchorResponse {
    private Long id;
    private Long version;
    private Boolean active;
    private Long createdAt;
    private Long updatedAt;
    private Integer chainId;
    private String contractAddress;
    private String txHash;
    private Long blockNumber;
    private Integer confirmations;
    private String status;
    private Long anchoredAt;
    private String explorerUrl;
}