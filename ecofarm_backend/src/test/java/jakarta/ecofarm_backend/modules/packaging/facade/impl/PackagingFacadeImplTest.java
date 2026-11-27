package jakarta.ecofarm_backend.modules.packaging.facade.impl;

import jakarta.ecofarm_backend.common.dto.ActorContext;
import jakarta.ecofarm_backend.common.dto.request.ExportQrLabelsRequest;
import jakarta.ecofarm_backend.common.enums.ErrorCode;
import jakarta.ecofarm_backend.common.enums.EventChainStatus;
import jakarta.ecofarm_backend.common.enums.EventReviewStatus;
import jakarta.ecofarm_backend.common.enums.EventType;
import jakarta.ecofarm_backend.common.exception.ConflictException;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.Batch;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.CultivationEvent;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.MerkleSnapshot;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.PackageEntity;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.QrCode;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.BatchRepository;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.MerkleSnapshotRepository;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.PackageRepository;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.QrCodeRepository;
import jakarta.ecofarm_backend.infrastructure.service.QrLabelExportService;
import org.junit.jupiter.api.Test;

import java.util.List;

import static jakarta.ecofarm_backend.support.TestDoubles.inject;
import static jakarta.ecofarm_backend.support.TestDoubles.invokePrivate;
import static jakarta.ecofarm_backend.support.TestDoubles.proxy;
import static org.junit.jupiter.api.Assertions.*;

class PackagingFacadeImplTest {
    private final PackagingFacadeImpl facade = new PackagingFacadeImpl();

    private static CultivationEvent event(EventType type, EventReviewStatus review, EventChainStatus chain) {
        return CultivationEvent.builder().seq(1).eventType(type).reviewStatus(review).status(chain).build();
    }

    // ---- pure helpers ----

    @Test
    void normalizeFormatDefaultsToPdf() {
        assertEquals("pdf", invokePrivate(facade, "normalizeFormat", (String) null));
        assertEquals("pdf", invokePrivate(facade, "normalizeFormat", "  "));
        assertEquals("pdf", invokePrivate(facade, "normalizeFormat", "XLS"));
        assertEquals("zpl", invokePrivate(facade, "normalizeFormat", " ZPL "));
        assertEquals("csv", invokePrivate(facade, "normalizeFormat", "CSV"));
    }

    @Test
    void serialRangeFilterIsInclusive() {
        List<QrCode> codes = List.of(
                QrCode.builder().serial(1).build(), QrCode.builder().serial(2).build(),
                QrCode.builder().serial(3).build());
        List<?> all = invokePrivate(facade, "filterByRange", codes, null, null);
        List<?> from2to3 = invokePrivate(facade, "filterByRange", codes, 2, 3);
        List<?> only2 = invokePrivate(facade, "filterByRange", codes, 2, 2);
        List<?> from4 = invokePrivate(facade, "filterByRange", codes, 4, null);
        assertEquals(3, all.size());
        assertEquals(2, from2to3.size());
        assertEquals(1, only2.size());
        assertEquals(0, from4.size());
    }

    @Test
    void activationPreconditionsAcceptHarvestedBatchWithConfirmedEvents() {
        Batch batch = Batch.builder().status("HARVESTED").harvestDate(java.time.LocalDate.now()).build();
        List<CultivationEvent> events = List.of(
                event(EventType.HARVEST, EventReviewStatus.APPROVED, EventChainStatus.CONFIRMED));
        List<?> missing = invokePrivate(facade, "validateActivationPreconditions", batch, events);
        assertTrue(missing.isEmpty());
    }

    @Test
    void activationPreconditionsListAllMissingItems() {
        Batch batch = Batch.builder().status("DRAFT").build();
        List<String> missing = invokePrivate(facade, "validateActivationPreconditions", batch, List.of());
        assertEquals(3, missing.size());
        assertTrue(missing.get(0).contains("QC_PASSED or HARVESTED"));
        assertTrue(missing.get(1).contains("no harvest record"));
        assertTrue(missing.get(2).contains("no cultivation events"));
    }

    @Test
    void unreviewedEventBlocksActivation() {
        Batch batch = Batch.builder().status("HARVESTED").harvestDate(java.time.LocalDate.now()).build();
        List<String> missing = invokePrivate(facade, "validateActivationPreconditions", batch,
                List.of(event(EventType.SOWING, EventReviewStatus.UNREVIEWED, EventChainStatus.PENDING)));
        assertEquals(1, missing.size());
        assertTrue(missing.get(0).contains("must be APPROVED"));
    }

    @Test
    void scannableCodeRewriteDecision() {
        // The rewrite branch replaces the code via the export service + uniqueness check.
        inject(facade, "qrLabelExportService", proxy(QrLabelExportService.class, (p, m, a) ->
                "ABCDEFGHIJKLMNOPQRSTUVWX".equals(m.getName()) ? "ZZZZZZZZZZZZZZZZZZZZZZZZ" : null));
        inject(facade, "qrCodeRepository", new QrCodeRepository() {
            @Override public boolean existsByCode(String code) { return false; }
        });

        boolean alreadyScannable = invokePrivate(facade, "ensureScannableCode",
                QrCode.builder().code("ABCDEFGHIJKLMNOPQRSTUVWX").build());
        boolean legacyRewritten = invokePrivate(facade, "ensureScannableCode", QrCode.builder().code("EF-0001").build());
        boolean nullRewritten = invokePrivate(facade, "ensureScannableCode", QrCode.builder().code(null).build());
        assertFalse(alreadyScannable);
        assertTrue(legacyRewritten);
        assertTrue(nullRewritten);
    }

    // ---- first print of preview-generated labels ----

    @Test
    void firstPrintOfPreviewGeneratedLabelsIsAllowed() {
        // Tem do màn hình xem trước sinh ra có status GENERATED. Lần in đầu tiên
        // phải được phép in (không bị chặn bởi QR_ALREADY_GENERATED) và không
        // tính là reprint.
        QrCode previewCode = QrCode.builder()
                .serial(1)
                .status("GENERATED")
                .code("ABCDEFGHIJKLMNOPQRSTUVWX")
                .signedPayload("payload")
                .signature("signature")
                .reprintCount(0)
                .build();

        inject(facade, "batchRepository", proxy(BatchRepository.class, (p, m, a) ->
                Batch.builder().id(1L).status("ACTIVE").batchCode("DL-1").build()));
        inject(facade, "packageRepository", new PackageRepository() {
            @Override public PackageEntity findLatestByBatchId(Long batchId) {
                PackageEntity pkg = new PackageEntity();
                inject(pkg, "id", 8L);
                pkg.setUnitCount(1);
                return pkg;
            }
        });
        inject(facade, "snapshotRepository", proxy(MerkleSnapshotRepository.class, (p, m, a) ->
                MerkleSnapshot.builder().merkleRoot("0xROOT").build()));
        inject(facade, "qrCodeRepository", new QrCodeRepository() {
            @Override public int countByPackageId(Long packageId) { return 1; }
            @Override public List<QrCode> findByPackageIdOrderBySerialAsc(Long id, Integer from, Integer to) {
                return List.of(previewCode);
            }
            @Override public QrCode merge(QrCode qrCode) { return qrCode; }
        });
        inject(facade, "qrLabelExportService", proxy(QrLabelExportService.class, (p, m, a) ->
                "exportPdf".equals(m.getName()) ? new byte[]{1} : null));
        inject(facade, "auditLogRepository",
                proxy(jakarta.ecofarm_backend.infrastructure.persistence.repository.AuditLogRepository.class,
                        (p, m, a) -> null));

        byte[] result = assertDoesNotThrow(() -> facade.exportQrLabels(1L,
                ExportQrLabelsRequest.builder().reprint(false).build(),
                new ActorContext(null, null, null)));

        assertNotNull(result);
        assertEquals("PRINTED", previewCode.getStatus());
        assertEquals(0, previewCode.getReprintCount());
    }
}
