package jakarta.ecofarm_backend.common.dto;

import lombok.Builder;

@Builder
public record ActorContext(Long actorId, String actorName, String ipAddr) {

    public static ActorContext empty() {
        return ActorContext.builder().build();
    }
}
