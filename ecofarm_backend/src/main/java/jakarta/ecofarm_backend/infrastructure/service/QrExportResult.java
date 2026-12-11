package jakarta.ecofarm_backend.infrastructure.service;

import jakarta.ecofarm_backend.infrastructure.persistence.entity.Batch;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.PackageEntity;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.QrCode;

import java.util.List;
import java.util.Map;

public record QrExportResult(
        Batch batch,
        PackageEntity pkg,
        List<QrCode> codesToPrint,
        String format,
        boolean reprint,
        String auditAction,
        Map<String, Object> auditDetail
) {}