package jakarta.ecofarm_backend.modules.verification.dto;

import jakarta.ecofarm_backend.common.dto.response.ProofBundle;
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
public class ProofBundleResponse {

    private String code;
    private PublicTrace trace;
    private ProofBundle proof;
    private VerifyResult verification;
}
