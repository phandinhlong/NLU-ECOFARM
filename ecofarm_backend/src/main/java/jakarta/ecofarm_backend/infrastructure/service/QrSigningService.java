package jakarta.ecofarm_backend.infrastructure.service;

import java.time.Instant;

public interface QrSigningService {

    record SignedQr(String kid, String alg, String payload, String signature, long signedAt) {
    }

    SignedQr sign(String code, String batchCode, int serial, String rootHex,
                  long iatEpochSeconds);

    default SignedQr sign(String code, String batchCode, int serial, String rootHex) {
        return sign(code, batchCode, serial, rootHex, Instant.now().getEpochSecond());
    }

    boolean knowsKey(String kid);

    boolean verify(String kid, String payload, String signatureBase64Url);
}
