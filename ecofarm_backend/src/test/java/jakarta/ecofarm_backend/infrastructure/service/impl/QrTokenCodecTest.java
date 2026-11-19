package jakarta.ecofarm_backend.infrastructure.service.impl;

import jakarta.ecofarm_backend.infrastructure.service.QrTokenCodec;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.security.KeyPair;
import java.security.KeyPairGenerator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QrTokenCodecTest {

    private static final String CODE = "7fK2mQ9xLp4TzR8sVn1BcY6d";
    private static final String BATCH = "BATCH-2026-001";
    private static final String ROOT = "0x9f2c7a1b3d4e5f60718293a4b5c6d7e8f90123456789abcdef0123456789abcd";
    private static final String KID = "qr-2026-01";

    private static KeyPair keyPair;
    private final QrTokenCodec codec = new QrTokenCodecImpl();

    @BeforeAll
    static void generateKeyPair() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("Ed25519");
        keyPair = generator.generateKeyPair();
    }

    @Test
    void buildAndParseRoundTrip() {
        String payload = codec.buildPayload(KID, CODE, BATCH, 42, ROOT, 1793250000L);
        QrTokenCodec.ParsedQr parsed = codec.parse(payload);

        assertEquals(KID, parsed.kid());
        assertEquals(CODE, parsed.code());
        assertEquals(BATCH, parsed.batchCode());
        assertEquals(42, parsed.serial());
        assertEquals(ROOT, parsed.rootHex());
        assertEquals(1793250000L, parsed.iat());
    }

    @Test
    void signatureVerifiesOnlyForExactPayload() {
        String payload = codec.buildPayload(KID, CODE, BATCH, 42, ROOT, 1793250000L);
        byte[] signature = codec.sign(keyPair.getPrivate(), payload);

        assertTrue(codec.verify(keyPair.getPublic(), payload, signature));
        assertFalse(codec.verify(keyPair.getPublic(), payload + "x", signature));
    }

    @Test
    void tamperedSignatureFails() {
        String payload = codec.buildPayload(KID, CODE, BATCH, 42, ROOT, 1793250000L);
        byte[] signature = codec.sign(keyPair.getPrivate(), payload);
        signature[0] ^= 0x01;

        assertFalse(codec.verify(keyPair.getPublic(), payload, signature));
    }

    @Test
    void repairCodeFailsSignature() {
        String payload = codec.buildPayload(KID, CODE, BATCH, 42, ROOT, 1793250000L);
        byte[] signature = codec.sign(keyPair.getPrivate(), payload);

        String tampered = payload.replace(CODE, "8fK2mQ9xLp4TzR8sVn1BcY6d");
        assertFalse(codec.verify(keyPair.getPublic(), tampered, signature));
    }

    @Test
    void serialAndIatMustBePositive() {
        assertThrows(IllegalArgumentException.class,
                () -> codec.buildPayload(KID, CODE, BATCH, 0, ROOT, 1793250000L));
        assertThrows(IllegalArgumentException.class,
                () -> codec.buildPayload(KID, CODE, BATCH, 1, ROOT, 0L));
    }

    @Test
    void rejectsInvalidCodeAndBatch() {
        assertThrows(IllegalArgumentException.class,
                () -> codec.buildPayload(KID, "short", BATCH, 1, ROOT, 1793250000L));
        assertThrows(IllegalArgumentException.class,
                () -> codec.buildPayload(KID, CODE, "BAD|BATCH", 1, ROOT, 1793250000L));
    }

    @Test
    void acceptsLongBatchCodeGeneratedFromGreenhouseCode() {
        // DL- + 32-char greenhouse code + -yyyyMMdd + duplicate suffix.
        String longBatch = "DL-ABCDEFGHIJKLMNOPQRSTUVWXYZ012345-20261118-1";

        String payload = codec.buildPayload(KID, CODE, longBatch, 42, ROOT, 1793250000L);

        assertEquals(longBatch, codec.parse(payload).batchCode());
    }

    @Test
    void acceptsBatchCodeWithCommonSeparators() {
        String batch = "NM_01 / KHU-A";

        String payload = codec.buildPayload(KID, CODE, batch, 42, ROOT, 1793250000L);

        assertEquals(batch, codec.parse(payload).batchCode());
    }

    @Test
    void rejectsBatchCodeWithControlCharactersOrOver64Chars() {
        assertThrows(IllegalArgumentException.class,
                () -> codec.buildPayload(KID, CODE, "BAD\nBATCH", 1, ROOT, 1793250000L));
        assertThrows(IllegalArgumentException.class,
                () -> codec.buildPayload(KID, CODE, "A".repeat(65), 1, ROOT, 1793250000L));
    }

    @Test
    void rootConversionRoundTrip() {
        String b64 = codec.hexToBase64Url(ROOT);
        assertEquals(ROOT, codec.base64UrlToHex(b64));
        assertEquals(43, b64.length(), "32-byte root should encode to 43 base64url chars");
    }

    @Test
    void rejectsMalformedPayload() {
        assertThrows(IllegalArgumentException.class, () -> codec.parse("EF1|1|only-three"));
        assertThrows(IllegalArgumentException.class, () -> codec.parse("EF2|1|" + KID + "|" + CODE
                + "|" + BATCH + "|1|" + codec.hexToBase64Url(ROOT) + "|1793250000"));
    }
}
