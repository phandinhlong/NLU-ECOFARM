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
public class TraceEventData {
    private Integer seq;
    private String eventType;
    private String status;
    private Long recordedAt;
    private String eventHash;
    private String actorRef;
}
