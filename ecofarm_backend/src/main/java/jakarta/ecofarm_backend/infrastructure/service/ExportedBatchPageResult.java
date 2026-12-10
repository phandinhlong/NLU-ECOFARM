package jakarta.ecofarm_backend.infrastructure.service;

import java.util.List;

public record ExportedBatchPageResult(
        List<ExportedBatchView> content,
        Long lastIndex,
        boolean hasMore
) {}