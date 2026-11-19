package jakarta.ecofarm_backend.infrastructure.service;

import java.time.Instant;

/**
 * Hợp đồng ký/xác thực token QR của tem truy xuất (FR-PCK QR signing).
 *
 * <p>Phía gọi chỉ phụ thuộc vào abstraction này, không phụ thuộc implementation
 * cụ thể; nhờ đó có thể thay thế bằng fake/stub khi test hoặc đổi thuật toán
 * ký mà không ảnh hưởng facade.</p>
 */
public interface QrSigningService {

    /**
     * Kết quả ký một tem QR, đủ dữ liệu để lưu DB và dựng URL in tem.
     */
    record SignedQr(String kid, String alg, String payload, String signature, long signedAt) {
    }

    /**
     * Ký token QR với key đang active.
     *
     * @param code            mã QR 24 ký tự base62
     * @param batchCode       mã lô
     * @param serial          số thứ tự tem trong lô (>= 1)
     * @param rootHex         Merkle root dạng hex 32 byte (có hoặc không có 0x)
     * @param iatEpochSeconds thời điểm ký (epoch giây)
     */
    SignedQr sign(String code, String batchCode, int serial, String rootHex,
                  long iatEpochSeconds);

    /**
     * Ký với thời điểm hiện tại.
     */
    default SignedQr sign(String code, String batchCode, int serial, String rootHex) {
        return sign(code, batchCode, serial, rootHex, Instant.now().getEpochSecond());
    }

    /**
     * Cho biết registry có public key cho {@code kid} hay không. Dùng để phân
     * biệt tem dùng khoá lạ (UNKNOWN_KEY) với tem bị sửa chữ ký (SIGNATURE_INVALID).
     */
    boolean knowsKey(String kid);

    /**
     * Xác thực chữ ký của một payload đã lưu. Trả về {@code false} cho mọi
     * trường hợp không xác thực được (kid lạ, base64 hỏng, sai độ dài, sai chữ ký)
     * để phía gọi không phải phân biệt lỗi kỹ thuật với tem giả.
     */
    boolean verify(String kid, String payload, String signatureBase64Url);
}
