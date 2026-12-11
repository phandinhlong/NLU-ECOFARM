package jakarta.ecofarm_backend.modules.packaging.facade.impl;

import jakarta.ecofarm_backend.common.dto.ActorContext;
import jakarta.ecofarm_backend.modules.packaging.dto.ExportQrLabelsRequest;
import jakarta.ecofarm_backend.common.enums.BatchStatus;
import jakarta.ecofarm_backend.common.enums.QrCodeStatus;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.Batch;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.PackageEntity;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.QrCode;
import jakarta.ecofarm_backend.infrastructure.service.AuditLogService;
import jakarta.ecofarm_backend.infrastructure.service.PackagingService;
import jakarta.ecofarm_backend.infrastructure.service.QrLabelExportService;
import jakarta.ecofarm_backend.infrastructure.service.QrLabelView;
import jakarta.ecofarm_backend.infrastructure.service.QrExportResult;
import jakarta.ecofarm_backend.infrastructure.service.QrCodePageResult;
import jakarta.ecofarm_backend.infrastructure.service.ExtraQrResult;
import jakarta.ecofarm_backend.infrastructure.service.ActivationResult;
import jakarta.ecofarm_backend.infrastructure.service.ExportedBatchPageResult;
import jakarta.ecofarm_backend.infrastructure.service.ExportedBatchView;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.MerkleSnapshot;
import jakarta.ecofarm_backend.modules.packaging.dto.ActivateBatchRequest;
import jakarta.ecofarm_backend.modules.packaging.dto.ActivateResponse;
import jakarta.ecofarm_backend.modules.packaging.dto.PackageResponse;
import jakarta.ecofarm_backend.support.TestDoubles;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static jakarta.ecofarm_backend.support.TestDoubles.inject;
import static jakarta.ecofarm_backend.support.TestDoubles.proxy;
import static org.junit.jupiter.api.Assertions.*;

class PackagingFacadeImplTest {
    private final PackagingFacadeImpl facade = new PackagingFacadeImpl();

    @BeforeEach
    void setUp() {
        inject(facade, "auditLogService", proxy(AuditLogService.class, (p, m, a) -> null));
    }

    @Test
    void activateBatchMapsResultToResponse() {
        Batch batch = Batch.builder().id(1L).status(BatchStatus.ACTIVE).batchCode("DL-1").build();
        PackageEntity pkg = new PackageEntity();
        TestDoubles.inject(pkg, "id", 10L);
        pkg.setPackageCode("PKG-DL-1-123");
        pkg.setUnitCount(100);
        pkg.setPackedAt(1000L);

        MerkleSnapshot snapshot = MerkleSnapshot.builder().id(20L).merkleRoot("0xROOT").leafCount(5).build();
        snapshot.setBatch(batch);

        ActivationResult result = new ActivationResult(batch, pkg, snapshot, "0xROOT", 5, 30L, Map.of());

        inject(facade, "packagingService", proxy(PackagingService.class, (p, m, a) -> {
            if ("activateBatch".equals(m.getName())) return result;
            return null;
        }));

        ActivateResponse response = facade.activateBatch(1L, new ActivateBatchRequest(100, null, null), new ActorContext(1L, null, null)).getData();

        assertEquals(1L, response.getBatchId());
        assertEquals("ACTIVE", response.getStatus());
        assertEquals(10L, response.getPackageInfo().getId());
        assertEquals("PKG-DL-1-123", response.getPackageInfo().getPackageCode());
        assertEquals(100, response.getPackageInfo().getUnitCount());
        assertEquals(20L, response.getSnapshotId());
        assertEquals("0xROOT", response.getMerkleRoot());
        assertEquals(5, response.getLeafCount());
    }

    @Test
    void exportQrLabelsDelegatesToServiceAndExports() {
        QrCode previewCode = QrCode.builder()
                .serial(1)
                .status(QrCodeStatus.GENERATED)
                .code("ABCDEFGHIJKLMNOPQRSTUVWX")
                .signedPayload("payload")
                .signature("signature")
                .reprintCount(0)
                .build();

        Batch batch = Batch.builder().id(1L).status(BatchStatus.ACTIVE).batchCode("DL-1").build();
        PackageEntity pkg = new PackageEntity();
        TestDoubles.inject(pkg, "id", 8L);
        pkg.setUnitCount(1);

        QrExportResult result = new QrExportResult(batch, pkg, List.of(previewCode), "pdf", false, "QR_GENERATED", Map.of());

        inject(facade, "packagingService", proxy(PackagingService.class, (p, m, a) -> {
            if ("prepareQrExport".equals(m.getName())) return result;
            return null;
        }));
        inject(facade, "qrLabelExportService", proxy(QrLabelExportService.class, (p, m, a) ->
                "exportPdf".equals(m.getName()) ? new byte[]{1, 2, 3} : null));

        byte[] resultBytes = facade.exportQrLabels(1L, ExportQrLabelsRequest.builder().reprint(false).build(), new ActorContext(null, null, null));

        assertNotNull(resultBytes);
        assertEquals(3, resultBytes.length);
    }

    @Test
    void previewQrLabelMapsViewToResponse() {
        QrLabelView view = new QrLabelView(1L, "DL-1", 10L, 42, "CODE123", "https://trace.com/t/CODE123", true, 1000L);

        inject(facade, "packagingService", proxy(PackagingService.class, (p, m, a) -> {
            if ("previewQrLabel".equals(m.getName())) return view;
            return null;
        }));

        var response = facade.previewQrLabel(1L, 42).getData();

        assertEquals(1L, response.getBatchId());
        assertEquals("DL-1", response.getBatchCode());
        assertEquals(10L, response.getPackageId());
        assertEquals(42, response.getSerial());
        assertEquals("CODE123", response.getCode());
        assertEquals("https://trace.com/t/CODE123", response.getTraceUrl());
        assertTrue(response.getSigned());
        assertEquals(1000L, response.getSignedAt());
    }

    @Test
    void listQrLabelsMapsViewsToResponses() {
        QrLabelView view1 = new QrLabelView(1L, "DL-1", 10L, 1, "CODE1", "https://trace.com/t/CODE1", false, null);
        QrLabelView view2 = new QrLabelView(1L, "DL-1", 10L, 2, "CODE2", "https://trace.com/t/CODE2", false, null);

        inject(facade, "packagingService", proxy(PackagingService.class, (p, m, a) -> {
            if ("listQrLabels".equals(m.getName())) return List.of(view1, view2);
            return null;
        }));

        var responses = facade.listQrLabels(1L).getData();

        assertEquals(2, responses.size());
        assertEquals("CODE1", responses.get(0).getCode());
        assertEquals("CODE2", responses.get(1).getCode());
    }
}
