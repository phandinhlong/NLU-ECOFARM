package jakarta.ecofarm_backend.infrastructure.service;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProofVerificationView {

    private boolean valid;
    private String computedRoot;
    private String expectedRoot;
    private String onChainRoot;
    private boolean onChainMatch;
    private String message;
}