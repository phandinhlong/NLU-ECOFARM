package jakarta.ecofarm_backend.infrastructure.service;

import java.security.PrivateKey;
import java.security.PublicKey;
import java.util.List;
import java.util.Optional;

/**
 * Hợp đồng quản lý khoá ký QR.
 *
 * <p>Implementation đọc khoá từ environment/.env; phía gọi chỉ thấy abstraction
 * nên không phụ thuộc nguồn khoá cụ thể.</p>
 */
public interface QrSigningKeyRegistry {

    record SigningKey(String kid, PrivateKey privateKey, PublicKey publicKey) {
    }

    record PublicKeyInfo(String kid, String alg, String publicKey, String status) {
    }

    /**
     * Khoá đang dùng để ký; ném {@link IllegalStateException} nếu chưa cấu hình.
     */
    SigningKey activeKey();

    /**
     * Public key theo {@code kid}, dùng để xác thực tem cũ sau khi xoay khoá.
     */
    Optional<PublicKey> findPublicKey(String kid);

    /**
     * Danh sách public key để app tải qua {@code /public/qr/keys}.
     */
    List<PublicKeyInfo> publicKeys();

    String activeKid();
}
