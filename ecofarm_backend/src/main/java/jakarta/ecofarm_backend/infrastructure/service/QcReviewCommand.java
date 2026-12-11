package jakarta.ecofarm_backend.infrastructure.service;

import jakarta.ecofarm_backend.common.enums.ReviewAction;

public record QcReviewCommand(
        Long batchId,
        ReviewAction action,
        String note,
        Long adminId,
        String clientIp
) {}
