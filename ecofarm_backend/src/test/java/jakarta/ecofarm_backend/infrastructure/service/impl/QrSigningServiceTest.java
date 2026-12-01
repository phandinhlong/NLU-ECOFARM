package jakarta.ecofarm_backend.infrastructure.service.impl;

import jakarta.ecofarm_backend.infrastructure.service.QrSigningKeyRegistry;
import jakarta.ecofarm_backend.infrastructure.service.QrSigningService;
import jakarta.ecofarm_backend.infrastructure.service.QrTokenCodec;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QrSigningServiceTest {

    private static final String CODE = "7fK2mQ9xLp4TzR8sVn1BcY6d";
    private static final String BATCH = "BATCH-2026-001";
    private static final String ROOT = "0x9f2c7a1b3d4e5f60718293a4b5c6d7e8f90123456789abcdef0123456789abcd";
    private static final String KID = "qr-test-01";
    private static final long IAT = 1793250000L;

    private static KeyPair keyPair;
    private static QrSigningService service;

    @BeforeAll
    static void setUp() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("Ed25519");
        keyPair = generator.generateKeyPair();

        QrTokenCodec codec = new QrTokenCodecImpl();
        QrSigningKeyRegistry registry = new QrSigningKeyRegistryImpl(
                KID, keyPair.getPrivate(), keyPair.getPublic(), Map.of());
        service = new QrSigningServiceImpl(codec, registry);
    }

    @Test
    void signProducesPayloadThatParsesBackToInputs() {
        QrSigningService.SignedQr signed = service.sign(CODE, BATCH, 7, ROOT, IAT);

        assertEquals(KID, signed.kid());
        assertEquals("Ed25519", signed.alg());
        assertEquals(IAT, signed.signedAt());

        QrTokenCodec.ParsedQr parsed = new QrTokenCodecImpl().parse(signed.payload());
        assertEquals(CODE, parsed.code());
        assertEquals(BATCH, parsed.batchCode());
        assertEquals(7, parsed.serial());
        assertEquals(ROOT, parsed.rootHex());
        assertEquals(IAT, parsed.iat());
    }

    @Test
    void signProducesVerifiableSignature() {
        QrSigningService.SignedQr signed = service.sign(CODE, BATCH, 7, ROOT, IAT);

        assertTrue(service.verify(signed.kid(), signed.payload(), signed.signature()));
    }

    @Test
    void verifyRejectsTamperedPayload() {
        QrSigningService.SignedQr signed = service.sign(CODE, BATCH, 7, ROOT, IAT);
        String tampered = signed.payload().replace(CODE, "8fK2mQ9xLp4TzR8sVn1BcY6d");

        assertNotEquals(signed.payload(), tampered);
        assertFalse(service.verify(signed.kid(), tampered, signed.signature()));
    }

    @Test
    void verifyRejectsTamperedSignature() {
        QrSigningService.SignedQr signed = service.sign(CODE, BATCH, 7, ROOT, IAT);
        String tampered = (signed.signature().charAt(0) == 'A' ? "B" : "A")
                + signed.signature().substring(1);

        assertFalse(service.verify(signed.kid(), signed.payload(), tampered));
    }

    @Test
    void verifyRejectsUnknownKid() {
        QrSigningService.SignedQr signed = service.sign(CODE, BATCH, 7, ROOT, IAT);

        assertFalse(service.verify("qr-other-99", signed.payload(), signed.signature()));
    }

    @Test
    void verifyRejectsMalformedSignature() {
        QrSigningService.SignedQr signed = service.sign(CODE, BATCH, 7, ROOT, IAT);

        assertFalse(service.verify(signed.kid(), signed.payload(), "not a base64url!"));
        assertFalse(service.verify(signed.kid(), signed.payload(), "AAAA"));
    }

    @Test
    void verifyRejectsNullInputs() {
        QrSigningService.SignedQr signed = service.sign(CODE, BATCH, 7, ROOT, IAT);

        assertFalse(service.verify(null, signed.payload(), signed.signature()));
        assertFalse(service.verify(signed.kid(), null, signed.signature()));
        assertFalse(service.verify(signed.kid(), signed.payload(), null));
    }

    @Test
    void eachSignatureIsStableForSamePayload() {
        QrSigningService.SignedQr first = service.sign(CODE, BATCH, 7, ROOT, IAT);
        QrSigningService.SignedQr second = service.sign(CODE, BATCH, 7, ROOT, IAT);

        assertEquals(first.payload(), second.payload());
        assertEquals(first.signature(), second.signature());
    }

    @Test
    void invalidLabelDataIsReportedAsSigningFailureNotRawIllegalArgument() {
        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> service.sign(CODE, "BAD|BATCH", 7, ROOT, IAT));

        assertTrue(error.getMessage().contains("batchCode"));
    }
}
