package jakarta.ecofarm_backend.infrastructure.service;

import jakarta.validation.constraints.NotBlank;

public record RecallCommand(
        @NotBlank(message = "Lý do thu hồi là bắt buộc") String reason
) {}
