package jakarta.ecofarm_backend.common.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Một lô đã xuất ra thị trường kèm tình trạng tem QR và neo blockchain,
 * dùng cho màn quản lý lô đã xuất.
 */
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExportedBatchResponse {
    private Long batchId;
    private String batchCode;
    private String status;
    private String greenhouseName;
    private String varietyName;
    private String harvestDate;
    private Long activatedAt;

    private Long packageId;
    private String packageCode;
    private Integer unitCount;

    /** Tổng số tem đã phát hành. */
    private int qrTotal;
    /** Số tem đã in (status PRINTED). */
    private int qrPrinted;
    /** Số tem đã sinh nhưng chưa in (status GENERATED). */
    private int qrGenerated;
    /** Tổng số lần in lại của các tem trong lô. */
    private long reprintTotal;

    /** Trạng thái neo: CONFIRMED / SUBMITTED / PENDING / FAILED. */
    private String anchorStatus;
    private String privateTxHash;
    private String publicTxHash;
}
