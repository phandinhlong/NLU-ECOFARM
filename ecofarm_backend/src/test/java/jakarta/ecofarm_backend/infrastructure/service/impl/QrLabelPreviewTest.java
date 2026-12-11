package jakarta.ecofarm_backend.infrastructure.service.impl;

import jakarta.ecofarm_backend.infrastructure.persistence.entity.Batch;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.QrCode;
import jakarta.ecofarm_backend.infrastructure.service.QrLabelExportService;
import jakarta.ecofarm_backend.infrastructure.service.QrLabelView;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QrLabelPreviewTest {

    private static final String BASE = "https://trace.ecofarm.vn";
    private static final String CODE = "7fK2mQ9xLp4TzR8sVn1BcY6d";
    private static final String PAYLOAD =
            "EF1|1|qr-dev-01|" + CODE + "|DL-NM01-20261118|42|"
                    + "q83N7mR2xLp9TzR8sVn1BcY6dK4hJ2fW5aE7uP0oI3yU|1793250000";
    private static final String SIGNATURE = "5Kd8SignatureEd25519Base64Url";

    private final QrLabelExportService service = new QrLabelExportServiceImpl();

    @Test
    void signedLabelUrlContainsPayloadAndSignature() {
        Batch batch = Batch.builder().id(7L).batchCode("DL-NM01-20261118").build();

        QrCode qr = QrCode.builder().id(99L).code(CODE).serial(42).build();
        qr.setSignedPayload(PAYLOAD);
        qr.setSignature(SIGNATURE);
        qr.setSignedAt(1793250000000L);

        QrLabelView view = service.buildLabelPreview(batch, 5L, qr, BASE);

        assertEquals(7L, view.batchId());
        assertEquals("DL-NM01-20261118", view.batchCode());
        assertEquals(5L, view.packageId());
        assertEquals(42, view.serial());
        assertEquals(CODE, view.code());
        assertTrue(view.signed());
        assertTrue(view.traceUrl().startsWith(BASE + "/t/" + CODE + "?p="));
        assertTrue(view.traceUrl().contains("&s=" + SIGNATURE));
    }

    @Test
    void legacyLabelKeepsPlainTraceUrl() {
        Batch batch = Batch.builder().id(7L).batchCode("DL-NM01-20261118").build();

        QrCode qr = QrCode.builder().id(100L).code(CODE).serial(1).build();

        QrLabelView view = service.buildLabelPreview(batch, 5L, qr, BASE);

        assertFalse(view.signed());
        assertEquals(BASE + "/t/" + CODE, view.traceUrl());
    }
}
