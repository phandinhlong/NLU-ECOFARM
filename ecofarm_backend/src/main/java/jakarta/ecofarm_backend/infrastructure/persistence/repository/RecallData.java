package jakarta.ecofarm_backend.infrastructure.persistence.repository;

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
public class RecallData {
    private String reason;
    private Long createdAt;
    private String revokeTxHash;
}
