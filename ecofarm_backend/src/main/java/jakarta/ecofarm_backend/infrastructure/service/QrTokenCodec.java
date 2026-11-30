package jakarta.ecofarm_backend.infrastructure.service;

import java.security.PrivateKey;
import java.security.PublicKey;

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
