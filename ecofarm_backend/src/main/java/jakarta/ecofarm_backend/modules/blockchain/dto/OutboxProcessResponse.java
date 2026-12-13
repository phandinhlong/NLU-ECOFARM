package jakarta.ecofarm_backend.modules.blockchain.dto;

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
public class OutboxProcessResponse {
    Boolean triggered;
    Long elapsedMs;
    String message;
}