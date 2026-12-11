package jakarta.ecofarm_backend.infrastructure.service;

import java.util.List;

public record ReconciliationPageView(
        int page,
        int size,
        long totalElements,
        int totalPages,
        long checkedAt,
        List<ReconciliationView> content
) {}
