package jakarta.ecofarm_backend.infrastructure.service.impl;

import jakarta.ecofarm_backend.common.enums.BatchStatus;
import jakarta.ecofarm_backend.common.enums.EventChainStatus;
import jakarta.ecofarm_backend.common.enums.EventReviewStatus;
import jakarta.ecofarm_backend.common.enums.EventType;
import jakarta.ecofarm_backend.common.exception.ConflictException;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.Batch;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.CultivationEvent;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.QrCode;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.QrCodeRepository;
import jakarta.ecofarm_backend.infrastructure.service.QrLabelExportService;
import org.junit.jupiter.api.Test;

import java.util.List;

import static jakarta.ecofarm_backend.support.TestDoubles.inject;
import static jakarta.ecofarm_backend.support.TestDoubles.invokePrivate;
import static jakarta.ecofarm_backend.support.TestDoubles.proxy;
import static org.junit.jupiter.api.Assertions.*;

class PackagingServiceImplTest {
    private final PackagingServiceImpl service = new PackagingServiceImpl();

    private static CultivationEvent event(EventType type, EventReviewStatus review, EventChainStatus chain) {
        return CultivationEvent.builder().seq(1).eventType(type).reviewStatus(review).status(chain).build();
    }

    @Test
    void normalizeFormatDefaultsToPdf() {
        assertEquals("pdf", invokePrivate(service, "normalizeFormat", (String) null));
        assertEquals("pdf", invokePrivate(service, "normalizeFormat", "  "));
        assertEquals("pdf", invokePrivate(service, "normalizeFormat", "XLS"));
        assertEquals("zpl", invokePrivate(service, "normalizeFormat", " ZPL "));
        assertEquals("csv", invokePrivate(service, "normalizeFormat", "CSV"));
    }

    @Test
    void serialRangeSliceIsInclusive() {
        List<QrCode> codes = List.of(
                QrCode.builder().qrCode("CODE1").build(),
                QrCode.builder().qrCode("CODE2").build(),
                QrCode.builder().qrCode("CODE3").build());
        List<?> all = invokePrivate(service, "sliceByRange", codes, null, null);
        List<?> from2to3 = invokePrivate(service, "sliceByRange", codes, 2, 3);
        List<?> only2 = invokePrivate(service, "sliceByRange", codes, 2, 2);
        List<?> from4 = invokePrivate(service, "sliceByRange", codes, 4, null);
        assertEquals(3, all.size());
        assertEquals(2, from2to3.size());
        assertEquals(1, only2.size());
        assertEquals(0, from4.size());
    }

    @Test
    void activationPreconditionsAcceptHarvestedBatchWithConfirmedEvents() {
        Batch batch = Batch.builder().status(BatchStatus.HARVESTED).actualHarvestDate(System.currentTimeMillis()).build();
        List<CultivationEvent> events = List.of(
                event(EventType.HARVEST, EventReviewStatus.APPROVED, EventChainStatus.CONFIRMED));
        List<?> missing = invokePrivate(service, "validateActivationPreconditions", batch, events);
        assertTrue(missing.isEmpty());
    }

    @Test
    void activationPreconditionsListAllMissingItems() {
        Batch batch = Batch.builder().status(BatchStatus.DRAFT).build();
        List<String> missing = invokePrivate(service, "validateActivationPreconditions", batch, List.of());
        assertEquals(3, missing.size());
        assertTrue(missing.get(0).contains("HARVESTED"));
        assertTrue(missing.get(1).contains("no harvest record"));
        assertTrue(missing.get(2).contains("no cultivation events"));
    }

    @Test
    void unreviewedEventBlocksActivation() {
        Batch batch = Batch.builder().status(BatchStatus.HARVESTED).actualHarvestDate(System.currentTimeMillis()).build();
        List<String> missing = invokePrivate(service, "validateActivationPreconditions", batch,
                List.of(event(EventType.SOWING, EventReviewStatus.UNREVIEWED, EventChainStatus.PENDING)));
        assertEquals(1, missing.size());
        assertTrue(missing.get(0).contains("must be APPROVED"));
    }

    @Test
    void supersededUnreviewedEventWithApprovedReplacementPassesActivationPreconditions() {
        Batch batch = Batch.builder().status(BatchStatus.HARVESTED).actualHarvestDate(System.currentTimeMillis()).build();
        List<String> missing = invokePrivate(service, "validateActivationPreconditions", batch, List.of(
                event(EventType.IRRIGATE, EventReviewStatus.UNREVIEWED, EventChainStatus.SUPERSEDED),
                event(EventType.IRRIGATE, EventReviewStatus.APPROVED, EventChainStatus.CONFIRMED)
        ));
        assertTrue(missing.isEmpty());
    }

    @Test
    void scannableCodeRewriteDecision() {
        inject(service, "qrLabelExportService", proxy(QrLabelExportService.class, (p, m, a) ->
                "generateRandomCode".equals(m.getName()) ? "ZZZZZZZZZZZZZZZZZZZZZZZZ" : null));
        inject(service, "qrCodeRepository", new QrCodeRepository() {
            @Override public boolean existsByCode(String code) { return false; }
        });

        boolean alreadyScannable = invokePrivate(service, "ensureScannableCode",
                QrCode.builder().qrCode("ABCDEFGHIJKLMNOPQRSTUVWX").build());
        boolean legacyRewritten = invokePrivate(service, "ensureScannableCode", QrCode.builder().qrCode("EF-0001").build());
        boolean nullRewritten = invokePrivate(service, "ensureScannableCode", QrCode.builder().qrCode(null).build());
        assertFalse(alreadyScannable);
        assertTrue(legacyRewritten);
        assertTrue(nullRewritten);
    }

    @Test
    void requireNoExtraQrCodes() {
        assertDoesNotThrow(() -> PackagingServiceImpl.requireNoExtraQrCodes(0, 5));
        assertDoesNotThrow(() -> PackagingServiceImpl.requireNoExtraQrCodes(1, 3));
        assertDoesNotThrow(() -> PackagingServiceImpl.requireNoExtraQrCodes(0, 0));
        assertDoesNotThrow(() -> PackagingServiceImpl.requireNoExtraQrCodes(5, 5));
        assertDoesNotThrow(() -> PackagingServiceImpl.requireNoExtraQrCodes(1, 1));

        ConflictException error = assertThrows(ConflictException.class,
                () -> PackagingServiceImpl.requireNoExtraQrCodes(6, 5));
        assertEquals(1, error.getErrors().size());
    }

    @Test
    void qrViewableStatusesIncludeActiveAnchoringShippedAndRecalled() {
        assertTrue((boolean) invokePrivate(service, "isQrViewableStatus", BatchStatus.ACTIVE));
        assertTrue((boolean) invokePrivate(service, "isQrViewableStatus", BatchStatus.ANCHORING));
        assertTrue((boolean) invokePrivate(service, "isQrViewableStatus", BatchStatus.SHIPPED));
        assertTrue((boolean) invokePrivate(service, "isQrViewableStatus", BatchStatus.RECALLED));
        assertFalse((boolean) invokePrivate(service, "isQrViewableStatus", BatchStatus.DRAFT));
        assertFalse((boolean) invokePrivate(service, "isQrViewableStatus", BatchStatus.HARVESTED));
    }
}
