package jakarta.ecofarm_backend.infrastructure.service;

import jakarta.ecofarm_backend.infrastructure.persistence.entity.Batch;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.PackageEntity;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.QrCode;

import java.util.List;

public record QrCodePageResult(
        Batch batch,
        PackageEntity pkg,
        List<QrCode> codes,
        long total,
        long totalCodes,
        int signedCodes,
        int fromSerial,
        int toSerial,
        long totalScans
) {}