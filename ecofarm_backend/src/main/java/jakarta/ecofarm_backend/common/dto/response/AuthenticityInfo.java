package jakarta.ecofarm_backend.common.dto.response;

import lombok.*;

@Builder
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class AuthenticityInfo {
    String status;
    String alg;
    String kid;
    String payload;
    String signature;
    Long signedAt;
}
