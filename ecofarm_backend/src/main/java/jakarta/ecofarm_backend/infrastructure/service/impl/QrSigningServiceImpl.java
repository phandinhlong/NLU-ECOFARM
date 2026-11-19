package jakarta.ecofarm_backend.infrastructure.service.impl;

import jakarta.ecofarm_backend.infrastructure.service.QrSigningKeyRegistry;
import jakarta.ecofarm_backend.infrastructure.service.QrSigningService;
import jakarta.ecofarm_backend.infrastructure.service.QrTokenCodec;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.security.PublicKey;
import java.util.Optional;

/**
 * Implementation mặc định của {@link QrSigningService}: ký Ed25519 trên đúng
 * chuỗi UTF-8 do {@link QrTokenCodec} sinh ra.
 */
@ApplicationScoped
public class QrSigningServiceImpl implements QrSigningService {

    /** Độ dài chữ ký Ed25519 cố định theo chuẩn RFC 8032. */
    private static final int ED25519_SIGNATURE_LENGTH = 64;

    @Inject
    private QrTokenCodec codec;

    @Inject
    private QrSigningKeyRegistry keyRegistry;

    public QrSigningServiceImpl() {
    }

    /**
     * Đường dẫn dành cho unit test, không dùng CDI.
     */
    QrSigningServiceImpl(QrTokenCodec codec, QrSigningKeyRegistry keyRegistry) {
        this.codec = codec;
        this.keyRegistry = keyRegistry;
    }

    @Override
    public SignedQr sign(String code, String batchCode, int serial, String rootHex,
                         long iatEpochSeconds) {
        QrSigningKeyRegistry.SigningKey key = keyRegistry.activeKey();
        String payload;
        try {
            payload = codec.buildPayload(key.kid(), code, batchCode, serial, rootHex,
                    iatEpochSeconds);
        } catch (IllegalArgumentException e) {
            // Dữ liệu lô/tem không khớp canonical payload: trả lỗi nghiệp vụ có
            // kiểm soát thay vì để IllegalArgumentException thành HTTP 500.
            throw new IllegalStateException(
                    "Invalid QR label data: " + e.getMessage(), e);
        }
        byte[] signature = codec.sign(key.privateKey(), payload);
        return new SignedQr(key.kid(), QrTokenCodec.ALGORITHM, payload,
                codec.base64Url(signature), iatEpochSeconds);
    }

    @Override
    public boolean knowsKey(String kid) {
        return kid != null && keyRegistry.findPublicKey(kid).isPresent();
    }

    @Override
    public boolean verify(String kid, String payload, String signatureBase64Url) {
        if (kid == null || payload == null || signatureBase64Url == null) {
            return false;
        }
        Optional<PublicKey> publicKey = keyRegistry.findPublicKey(kid);
        if (publicKey.isEmpty()) {
            return false;
        }
        try {
            byte[] signature = codec.base64UrlDecode(signatureBase64Url);
            if (signature.length != ED25519_SIGNATURE_LENGTH) {
                return false;
            }
            return codec.verify(publicKey.get(), payload, signature);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
