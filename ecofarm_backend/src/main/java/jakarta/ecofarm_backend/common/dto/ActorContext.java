package jakarta.ecofarm_backend.common.dto;

import lombok.Builder;

/**
 * Người thực hiện thao tác, gom từ {@code SecurityContext} và {@code HttpServletRequest}.
 * <p>
 * Tách riêng để các method facade không phải nhận 3 tham số rời
 * (actorId, actorName, ipAddr) cùng lúc với dữ liệu nghiệp vụ.
 */
@Builder
public record ActorContext(Long actorId, String actorName, String ipAddr) {

    public static ActorContext empty() {
        return ActorContext.builder().build();
    }
}
