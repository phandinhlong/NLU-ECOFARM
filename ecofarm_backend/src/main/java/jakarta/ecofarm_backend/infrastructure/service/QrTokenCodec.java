package jakarta.ecofarm_backend.infrastructure.service;

import java.security.PrivateKey;
import java.security.PublicKey;

/**
 * Canonical QR token v1.
 *
 * <pre>
 * EF1|1|{kid}|{code}|{batchCode}|{serial}|{root_b64url}|{iat}
 * </pre>
 *
 * The Ed25519 signature is computed over the exact UTF-8 bytes of the payload string.
 */
public interface QrTokenCodec {

    String VERSION = "1";
    String PREFIX = "EF1";
    String ALGORITHM = "Ed25519";

    record ParsedQr(String kid, String code, String batchCode, int serial,
                    String rootHex, long iat) {
    }

    String buildPayload(String kid, String code, String batchCode, int serial,
                        String rootHex, long iatSeconds);

    ParsedQr parse(String payload);

    byte[] sign(PrivateKey key, String payload);

    boolean verify(PublicKey key, String payload, byte[] signature);

    String base64Url(byte[] bytes);

    byte[] base64UrlDecode(String value);

    String hexToBase64Url(String hex);

    String base64UrlToHex(String value);

    byte[] hexToBytes(String hex);

    String bytesToHex(byte[] bytes);
}
